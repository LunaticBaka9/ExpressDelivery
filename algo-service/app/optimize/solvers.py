"""
任务 2：智能优化模块（optimize/solvers.py）

本模块解决带载重、时间窗与优先级约束的多车路径规划问题（CVRPTW），包含 4 个核心函数：
    1. decode_and_evaluate : 统一“解码 + 适应度评估”函数，把一个配送点排列切分成多车路线并打分；
    2. solve_greedy        : 贪心基线求解器（最近邻 + 优先级奖励），同时作为 GA 与 SA 的优质初始种子；
    3. solve_ga            : 遗传算法（Genetic Algorithm）求解器 —— 群体进化 + 精英保留 + OX 顺序交叉 + 交换变异；
    4. solve_sa            : 模拟退火（Simulated Annealing）求解器 —— 单解邻域搜索 + Metropolis 概率接收 + 指数降温。

解的编码方式（Permutation Encoding / 排列编码）：
    假设有 N 个待配送站点，则一个“染色体/候选解”就是一个长度为 N 的不重复站点编号排列，
    例如：order = ["B01", "C01", "D01", "E01"]。
    这种编码天然保证每个配送点“恰好被访问一次”，极大简化了交叉与扰动操作。
"""

import math
import random
from typing import Dict, List, Tuple
from app.datastructure.route_linked_list import DeliveryRouteLinkedList
from app.rules.rule_engine import RuleEngine
from app.schemas import NodeDTO, VehicleDTO, VehicleRouteResult


def evaluate_linked_route(
    route_list: DeliveryRouteLinkedList,
    center_no: str,
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
) -> VehicleRouteResult:
    """
    沿双向链表 head -> next -> ... -> tail 遍历评估单车停靠链：
    逐节点写入分段距离/耗时、累计里程、累计载重、预计到达/离开时间与展开物理路径。
    """
    full_path: List[str] = []
    arrival_times: Dict[str, float] = {}
    total_dist = 0.0
    total_time = 0.0
    total_load = 0.0

    cur = route_list.head
    while cur is not None:
        if cur.prev is None:
            # 出发中心头节点初始化
            cur.leg_distance = 0.0
            cur.leg_time_min = 0.0
            cur.cumulative_distance = 0.0
            cur.cumulative_load = 0.0
            cur.arrival_time_min = 0.0
            cur.departure_time_min = 0.0
            cur.leg_path = [cur.site_no]
            full_path.append(cur.site_no)
            arrival_times[cur.site_no] = 0.0
        else:
            prev_no = cur.prev.site_no
            curr_no = cur.site_no
            seg_dist = dist_matrix.get((prev_no, curr_no), 1e9)
            seg_time = time_matrix.get((prev_no, curr_no), 1e9)
            seg_path = path_matrix.get((prev_no, curr_no), [])

            if seg_dist >= 1e8 or not seg_path:
                total_dist += 1e9
                total_time += 1e9
                cur.leg_distance = 1e9
                cur.leg_time_min = 1e9
                cur.leg_path = []
            else:
                if len(seg_path) > 1:
                    full_path.extend(seg_path[1:])
                total_dist += seg_dist
                total_time += seg_time
                cur.leg_distance = seg_dist
                cur.leg_time_min = seg_time
                cur.leg_path = list(seg_path)

            is_return_center = cur is route_list.tail and curr_no == center_no
            if not is_return_center and curr_no != center_no:
                if total_time < cur.earliest_minute:
                    total_time = float(cur.earliest_minute)
                cur.arrival_time_min = total_time
                arrival_times[curr_no] = round(total_time, 2)
                total_time += cur.service_min
                cur.departure_time_min = total_time
                total_load += cur.weight
            else:
                cur.arrival_time_min = total_time
                cur.departure_time_min = total_time

            cur.cumulative_distance = total_dist
            cur.cumulative_load = total_load

        cur = cur.next

    return VehicleRouteResult(
        vehicle_id=route_list.vehicle_id,
        stop_sequence=route_list.to_stop_sequence(),
        stop_chain=route_list.to_node_dtos(),
        full_path=full_path,
        total_load=round(total_load, 2),
        total_distance=round(total_dist, 3),
        total_time_min=round(total_time, 2),
        arrival_times=arrival_times,
    )


def evaluate_route_linked_lists(
    route_lists: List[DeliveryRouteLinkedList],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
    default_max_load: float = 100.0,
) -> Tuple[float, float, float, List[VehicleRouteResult]]:
    """对一组已构建（或经动态调整）的双向链表路线执行全局评估与规则校验。"""
    vehicles_map = {v.vehicle_id: v for v in vehicles}
    routes = [
        evaluate_linked_route(rl, center_no, dist_matrix, time_matrix, path_matrix)
        for rl in route_lists
        if rl.size > 0
    ]
    total_distance = round(sum(r.total_distance for r in routes), 3)
    total_time_min = round(sum(r.total_time_min for r in routes), 2)
    report = rule_engine.evaluate(
        routes,
        nodes_map,
        vehicles_map,
        dist_matrix=dist_matrix,
        default_max_load=default_max_load,
    )
    fitness_cost = total_distance + 0.2 * total_time_min + report.total_penalty
    return fitness_cost, total_distance, total_time_min, routes


def decode_and_evaluate(
    order: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
    max_capacity: float = 100.0,
) -> Tuple[float, float, float, List[VehicleRouteResult]]:
    """
    核心解码与适应度（代价）评估函数 —— GA、SA、Greedy 共用。

    支持两种运力模式：
      - 统一运力模式（vehicles 为空）：按单车上限 max_capacity 自动切分为 V1, V2, ... 若干配送趟次；
      - 显式车队模式（兼容旧调用方传固定 vehicles）：按所传车辆数量与各自载重切分。
    """
    # 统一防御直接调用：零需求站点即使出现在排列中也不生成配送停靠链。
    order = [site_no for site_no in order if nodes_map[site_no].demand > 0]
    route_lists: List[DeliveryRouteLinkedList] = []
    idx = 0
    n = len(order)

    if vehicles:
        for v_idx, vehicle in enumerate(vehicles):
            stops: List[str] = []
            load = 0.0
            while idx < n:
                site_no = order[idx]
                w = nodes_map[site_no].weight
                is_last_vehicle = v_idx == len(vehicles) - 1
                if stops and (load + w > vehicle.max_load) and not is_last_vehicle:
                    break
                stops.append(site_no)
                load += w
                idx += 1

            if not stops:
                continue

            seq = [center_no] + stops + [center_no]
            route_lists.append(
                DeliveryRouteLinkedList.from_stop_sequence(vehicle.vehicle_id, seq, nodes_map)
            )
    else:
        # 统一运力参数模式：按单车最大载重 max_capacity 自动切分配送班次（V1, V2, ...）
        trip_idx = 1
        while idx < n:
            stops = []
            load = 0.0
            while idx < n:
                site_no = order[idx]
                w = nodes_map[site_no].weight
                if stops and (load + w > max_capacity + 1e-6):
                    break
                stops.append(site_no)
                load += w
                idx += 1
            seq = [center_no] + stops + [center_no]
            route_lists.append(
                DeliveryRouteLinkedList.from_stop_sequence(f"V{trip_idx}", seq, nodes_map)
            )
            trip_idx += 1

    return evaluate_route_linked_lists(
        route_lists,
        center_no,
        nodes_map,
        vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
        default_max_load=max_capacity,
    )


def solve_greedy(
    delivery_nos: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
    max_capacity: float = 100.0,
) -> Tuple[List[str], List[float]]:
    unvisited = set(delivery_nos)
    order: List[str] = []
    cur = center_no
    while unvisited:
        nxt = min(
            unvisited,
            key=lambda s: (dist_matrix.get((cur, s), 1e9) - nodes_map[s].priority * 1.5),
        )
        order.append(nxt)
        unvisited.remove(nxt)
        cur = nxt
    cost, _, _, _ = decode_and_evaluate(
        order,
        center_no,
        nodes_map,
        vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
        max_capacity=max_capacity,
    )
    return order, [round(cost, 2)]


def solve_ga(
    delivery_nos: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
    generations: int = 60,
    pop_size: int = 24,
    max_capacity: float = 100.0,
    *, trace=None,
) -> Tuple[List[str], List[float]]:
    if len(delivery_nos) <= 1:
        cost, _, _, _ = decode_and_evaluate(
            delivery_nos,
            center_no,
            nodes_map,
            vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            max_capacity=max_capacity,
        )
        return delivery_nos, [round(cost, 2)]

    rng = random.Random(42)
    population = [rng.sample(delivery_nos, len(delivery_nos)) for _ in range(pop_size)]
    greedy_seed, _ = solve_greedy(
        delivery_nos,
        center_no,
        nodes_map,
        vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
        max_capacity=max_capacity,
    )
    population[0] = greedy_seed

    def eval_cost(ind: List[str]) -> float:
        return decode_and_evaluate(
            ind,
            center_no,
            nodes_map,
            vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            max_capacity=max_capacity,
        )[0]

    history: List[float] = []
    best_ind = population[0]
    best_cost = eval_cost(best_ind)

    for _ in range(generations):
        scored = [(eval_cost(ind), ind) for ind in population]
        scored.sort(key=lambda x: x[0])

        if scored[0][0] < best_cost:
            best_cost, best_ind = scored[0][0], list(scored[0][1])
        history.append(round(best_cost, 2))

        elites = [list(x[1]) for x in scored[: max(2, pop_size // 4)]]
        if trace is not None:
            trace.generation(scored, len(elites), best_ind, best_cost)
        new_pop = list(elites)

        while len(new_pop) < pop_size:
            p1, p2 = rng.sample(elites, 2) if len(elites) >= 2 else (elites[0], elites[0])
            a, b = sorted(rng.sample(range(len(delivery_nos)), 2))
            child = [None] * len(delivery_nos)
            child[a : b + 1] = p1[a : b + 1]
            fill = [g for g in p2 if g not in child]
            f_idx = 0
            for i in range(len(child)):
                if child[i] is None:
                    child[i] = fill[f_idx]
                    f_idx += 1

            swap = None
            if rng.random() < 0.25:
                i, j = rng.sample(range(len(child)), 2)
                child[i], child[j] = child[j], child[i]

                swap = (i, j)
            if trace is not None:
                trace.child(p1, p2, a, b, child, swap)
            new_pop.append(child)

        population = new_pop

    return best_ind, history


def solve_sa(
    delivery_nos: List[str],
    center_no: str,
    nodes_map: Dict[str, NodeDTO],
    vehicles: List[VehicleDTO],
    dist_matrix: Dict[Tuple[str, str], float],
    time_matrix: Dict[Tuple[str, str], float],
    path_matrix: Dict[Tuple[str, str], List[str]],
    rule_engine: RuleEngine,
    iterations: int = 200,
    max_capacity: float = 100.0,
    *, trace=None,
) -> Tuple[List[str], List[float]]:
    if len(delivery_nos) <= 1:
        cost, _, _, _ = decode_and_evaluate(
            delivery_nos,
            center_no,
            nodes_map,
            vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            max_capacity=max_capacity,
        )
        return delivery_nos, [round(cost, 2)]

    rng = random.Random(42)
    cur, _ = solve_greedy(
        delivery_nos,
        center_no,
        nodes_map,
        vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
        max_capacity=max_capacity,
    )
    cur_cost = decode_and_evaluate(
        cur,
        center_no,
        nodes_map,
        vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
        max_capacity=max_capacity,
    )[0]
    best, best_cost = list(cur), cur_cost

    temp = 100.0
    cooling = 0.97
    history: List[float] = []

    for _ in range(iterations):
        cand = list(cur)
        i, j = rng.sample(range(len(cand)), 2)
        cand[i], cand[j] = cand[j], cand[i]

        cand_cost = decode_and_evaluate(
            cand,
            center_no,
            nodes_map,
            vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            max_capacity=max_capacity,
        )[0]
        delta = cand_cost - cur_cost

        draw = None if delta < 0 else rng.random()
        probability = 1.0 if delta < 0 else math.exp(-delta / max(temp, 1e-6))
        accepted = draw is None or draw < probability
        if trace is not None:
            trace.append(dict(current=cur, cost=cur_cost, candidate=cand, candidateCost=cand_cost,
                              swap=(i, j), delta=delta, probability=probability, draw=draw,
                              accepted=accepted, temperature=temp, improved=cand_cost < best_cost))
        if accepted:
            cur, cur_cost = cand, cand_cost
            if cur_cost < best_cost:
                best, best_cost = list(cur), cur_cost

        if trace is not None:
            trace[-1].update(best=best, bestCost=best_cost, after=cur_cost)
        temp *= cooling
        history.append(round(best_cost, 2))

    return best, history
