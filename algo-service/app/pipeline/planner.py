"""
综合系统集成流水线（pipeline/planner.py）

按 5 步闭环串联全部核心模块：
    Step 1 [predict]  评估路网通行系数 traffic_factor（未开启时固定 1.0）
    Step 2 [search]   构建纯双向无向图邻接矩阵并预计算全源最短路径/耗时矩阵
    Step 3 [optimize] 根据调度策略执行 GA / SA / GREEDY 求解最优配送序列（按单车最大载重自动分趟）
    Step 4 [decode]   通过双向链表 DeliveryRouteLinkedList 还原各趟停靠链、累计里程与到达时间
    Step 5 [rules]    使用 RuleEngine 执行载重、时间窗、优先级与通车规则校验
"""

from typing import List, Tuple
from app.datastructure.route_linked_list import DeliveryRouteLinkedList, RouteStopNode
from app.optimize.solvers import (
    decode_and_evaluate,
    evaluate_route_linked_lists,
    solve_ga,
    solve_greedy,
    solve_sa,
)
from app.predict.predictor import predictor
from app.rules.rule_engine import RuleEngine
from app.schemas import PlanRequest, PlanResponse, RouteAdjustRequest, VehicleDTO
from app.search.pathfinder import PathFinder


def _resolve_capacity_and_speed(
    max_capacity: float | None,
    vehicle_speed: float | None,
    vehicles: List[VehicleDTO] | None,
) -> Tuple[float, float, List[VehicleDTO]]:
    """
    统一解析运力参数：
    - 优先采用统一参数 max_capacity / vehicle_speed（此时 vehicles 置空以启用自动按载重切分）；
    - 若调用方未提供 max_capacity 但传了旧版 vehicles，则兼容沿用该固定车队列表。
    """
    if max_capacity is not None:
        resolved_cap = max_capacity
        resolved_speed = vehicle_speed if vehicle_speed is not None else (
            vehicles[0].speed_km_per_min if vehicles else 0.5
        )
        return resolved_cap, resolved_speed, []

    if vehicles:
        resolved_cap = vehicles[0].max_load
        resolved_speed = vehicle_speed if vehicle_speed is not None else vehicles[0].speed_km_per_min
        return resolved_cap, resolved_speed, vehicles

    return 100.0, (vehicle_speed if vehicle_speed is not None else 0.5), []


def run_delivery_plan(req: PlanRequest) -> PlanResponse:
    """串联“路况评估 -> 无向图搜索 -> 智能优化 -> 链表解码 -> 规则校验”的端到端规划流水线。"""
    delivery_nos = [
        n.site_no for n in req.nodes
        if n.site_no != req.center_no and n.demand > 0
    ]
    if not delivery_nos:
        raise ValueError("当前没有需要配送的站点")

    max_capacity, vehicle_speed, legacy_vehicles = _resolve_capacity_and_speed(
        req.max_capacity, req.vehicle_speed, req.vehicles
    )

    traffic_factor = (
        predictor.predict_traffic_factor(req.env_features) if req.enable_prediction else 1.0
    )

    pathfinder = PathFinder(
        req.nodes,
        req.edges,
        traffic_factor=traffic_factor,
        default_speed_km_per_min=vehicle_speed,
    )
    nodes_map = {n.site_no: n for n in req.nodes}
    # 零需求站点仍参与最短路矩阵，可作为途经节点，但不进入配送任务排列。
    all_target_nos = [n.site_no for n in req.nodes]

    dist_matrix, time_matrix, path_matrix = pathfinder.build_all_pairs_matrix(all_target_nos)
    unreachable = [
        site_no for site_no in delivery_nos
        if dist_matrix.get((req.center_no, site_no), 1e9) >= 1e8
    ]
    if unreachable:
        raise ValueError("有配送需求的站点不可达: " + "、".join(unreachable))
    rule_engine = RuleEngine()

    if req.algorithm == "GA":
        best_order, history = solve_ga(
            delivery_nos,
            req.center_no,
            nodes_map,
            legacy_vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            generations=req.ga_generations,
            max_capacity=max_capacity,
        )
    elif req.algorithm == "SA":
        best_order, history = solve_sa(
            delivery_nos,
            req.center_no,
            nodes_map,
            legacy_vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            iterations=req.sa_iterations,
            max_capacity=max_capacity,
        )
    else:
        best_order, history = solve_greedy(
            delivery_nos,
            req.center_no,
            nodes_map,
            legacy_vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            max_capacity=max_capacity,
        )

    _, total_dist, total_time, routes = decode_and_evaluate(
        best_order,
        req.center_no,
        nodes_map,
        legacy_vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
        max_capacity=max_capacity,
    )

    vehicles_map = {v.vehicle_id: v for v in legacy_vehicles}
    rule_report = rule_engine.evaluate(
        routes,
        nodes_map,
        vehicles_map,
        dist_matrix=dist_matrix,
        default_max_load=max_capacity,
    )
    graph_summary = pathfinder.summarize_graph(start_no=req.center_no)

    return PlanResponse(
        algorithm=req.algorithm,
        total_distance=total_dist,
        total_time_min=total_time,
        routes=routes,
        convergence_history=history,
        predicted_traffic_factor=traffic_factor,
        rule_report=rule_report,
        graph_summary=graph_summary,
    )


def adjust_delivery_route(req: RouteAdjustRequest) -> PlanResponse:
    """
    基于双向链表对已有配送规划路线执行局部动态调整（临时插单、撤单、上下调序、互换），
    调整后结合无向图最短路矩阵、统一运力参数与路况系数实时重算里程、耗时与规则约束。
    """
    max_capacity, vehicle_speed, legacy_vehicles = _resolve_capacity_and_speed(
        req.max_capacity, req.vehicle_speed, req.vehicles
    )

    traffic_factor = (
        predictor.predict_traffic_factor(req.env_features) if req.enable_prediction else 1.0
    )
    pathfinder = PathFinder(
        req.nodes,
        req.edges,
        traffic_factor=traffic_factor,
        default_speed_km_per_min=vehicle_speed,
    )
    nodes_map = {n.site_no: n for n in req.nodes}
    if req.center_no not in nodes_map:
        raise ValueError(f"配送中心不存在: {req.center_no}")

    route_lists = []
    target_list = None
    for snap in req.routes:
        # 兼容旧规划快照：调整时去掉零需求停靠点，保留完整路网用于途经计算。
        seq = [req.center_no] + [
            site_no for site_no in snap.stop_sequence
            if site_no != req.center_no and site_no in nodes_map and nodes_map[site_no].demand > 0
        ] + [req.center_no]
        if len(seq) < 2:
            seq = [req.center_no, req.center_no]
        rl = DeliveryRouteLinkedList.from_stop_sequence(snap.vehicle_id, seq, nodes_map)
        if snap.vehicle_id == req.target_vehicle_id:
            target_list = rl
        route_lists.append(rl)

    if target_list is None:
        raise ValueError(f"未找到目标车辆路线: {req.target_vehicle_id}")

    op = req.operation
    if op == "INSERT_AFTER":
        if req.site_no not in nodes_map:
            raise ValueError(f"待插入站点不在当前场景中: {req.site_no}")
        if req.site_no == req.center_no:
            raise ValueError("不能将配送中心作为临时配送点插入")
        if nodes_map[req.site_no].demand <= 0:
            raise ValueError("零需求站点不能作为配送任务插入")
        anchor = req.anchor_site_no or req.center_no
        target_list.insert_after(anchor, RouteStopNode.from_node_dto(nodes_map[req.site_no]))
    elif op == "INSERT_BEFORE":
        if req.site_no not in nodes_map:
            raise ValueError(f"待插入站点不在当前场景中: {req.site_no}")
        if req.site_no == req.center_no:
            raise ValueError("不能将配送中心作为临时配送点插入")
        if nodes_map[req.site_no].demand <= 0:
            raise ValueError("零需求站点不能作为配送任务插入")
        anchor = req.anchor_site_no or req.center_no
        target_list.insert_before(anchor, RouteStopNode.from_node_dto(nodes_map[req.site_no]))
    elif op == "REMOVE":
        target_list.remove_by_site_no(req.site_no)
    elif op == "MOVE_UP":
        target_list.move_up(req.site_no)
    elif op == "MOVE_DOWN":
        target_list.move_down(req.site_no)
    elif op == "SWAP":
        if not req.anchor_site_no:
            raise ValueError("SWAP 操作必须提供另一个站点编号 anchor_site_no")
        target_list.swap_sites(req.site_no, req.anchor_site_no)

    all_target_nos = [n.site_no for n in req.nodes]
    dist_matrix, time_matrix, path_matrix = pathfinder.build_all_pairs_matrix(all_target_nos)
    rule_engine = RuleEngine()
    cost, total_dist, total_time, routes = evaluate_route_linked_lists(
        route_lists,
        req.center_no,
        nodes_map,
        legacy_vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
        default_max_load=max_capacity,
    )
    vehicles_map = {v.vehicle_id: v for v in legacy_vehicles}
    rule_report = rule_engine.evaluate(
        routes,
        nodes_map,
        vehicles_map,
        dist_matrix=dist_matrix,
        default_max_load=max_capacity,
    )
    graph_summary = pathfinder.summarize_graph(start_no=req.center_no)

    return PlanResponse(
        algorithm=req.algorithm,
        total_distance=total_dist,
        total_time_min=total_time,
        routes=routes,
        convergence_history=[round(cost, 2)],
        predicted_traffic_factor=traffic_factor,
        rule_report=rule_report,
        graph_summary=graph_summary,
    )
