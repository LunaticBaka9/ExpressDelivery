from app.optimize.solvers import decode_and_evaluate, solve_ga, solve_greedy, solve_sa
from app.predict.predictor import predictor
from app.rules.rule_engine import RuleEngine
from app.schemas import PlanRequest, PlanResponse
from app.search.pathfinder import PathFinder


def run_delivery_plan(req: PlanRequest) -> PlanResponse:
    """任务5：综合系统集成 —— 串联 预测 -> 路径搜索 -> 智能优化 -> 规则校验"""
    traffic_factor = (
        predictor.predict_traffic_factor(req.env_features) if req.enable_prediction else 1.0
    )

    pathfinder = PathFinder(req.nodes, req.edges, traffic_factor=traffic_factor)
    nodes_map = {n.site_no: n for n in req.nodes}
    delivery_nos = [n.site_no for n in req.nodes if n.site_no != req.center_no]
    all_target_nos = [req.center_no] + delivery_nos

    dist_matrix, time_matrix, path_matrix = pathfinder.build_all_pairs_matrix(all_target_nos)
    rule_engine = RuleEngine()

    if req.algorithm == "GA":
        best_order, history = solve_ga(
            delivery_nos,
            req.center_no,
            nodes_map,
            req.vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            generations=req.ga_generations,
        )
    elif req.algorithm == "SA":
        best_order, history = solve_sa(
            delivery_nos,
            req.center_no,
            nodes_map,
            req.vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
            iterations=req.sa_iterations,
        )
    else:
        best_order, history = solve_greedy(
            delivery_nos,
            req.center_no,
            nodes_map,
            req.vehicles,
            dist_matrix,
            time_matrix,
            path_matrix,
            rule_engine,
        )

    _, total_dist, total_time, routes = decode_and_evaluate(
        best_order,
        req.center_no,
        nodes_map,
        req.vehicles,
        dist_matrix,
        time_matrix,
        path_matrix,
        rule_engine,
    )
    vehicles_map = {v.vehicle_id: v for v in req.vehicles}
    rule_report = rule_engine.evaluate(routes, nodes_map, vehicles_map)

    return PlanResponse(
        algorithm=req.algorithm,
        total_distance=total_dist,
        total_time_min=total_time,
        routes=routes,
        convergence_history=history,
        predicted_traffic_factor=traffic_factor,
        rule_report=rule_report,
    )
