"""
任务 5：综合系统集成流水线（pipeline/planner.py）

本模块充当整个 AI 算法微服务的“总编排器”，按如下 5 步闭环依次串联全部核心模块：
    Step 1 [predict]  随机森林预测拥堵系数 traffic_factor（若未开启预测则固定 1.0）
    Step 2 [search]   用带权图 PathFinder 预计算中心与所有配送点之间的全源最短路径/耗时矩阵
    Step 3 [optimize] 根据请求参数分发给 GA（遗传算法）/ SA（模拟退火）/ GREEDY（贪心基线）求解最优配送排列
    Step 4 [decode]   对最优排列执行最终解码，还原各车辆完整物理路径、载重与各站预计到达时间
    Step 5 [rules]    用 RuleEngine 生成最终可解释的合规报告并封装 PlanResponse 返回上游
"""

from app.optimize.solvers import decode_and_evaluate, solve_ga, solve_greedy, solve_sa
from app.predict.predictor import predictor
from app.rules.rule_engine import RuleEngine
from app.schemas import PlanRequest, PlanResponse
from app.search.pathfinder import PathFinder


def run_delivery_plan(req: PlanRequest) -> PlanResponse:
    """串联“预测 -> 路径搜索 -> 智能优化 -> 解码 -> 规则校验”的端到端规划流水线。"""
    # ---------- Step 1：机器学习预测动态路网拥堵系数 ----------
    traffic_factor = (
        predictor.predict_traffic_factor(req.env_features) if req.enable_prediction else 1.0
    )

    # ---------- Step 2：构建动态路网并预计算全源最短路径/时间矩阵 ----------
    pathfinder = PathFinder(req.nodes, req.edges, traffic_factor=traffic_factor)
    nodes_map = {n.site_no: n for n in req.nodes}
    # 过滤出除配送中心以外的所有待配送站点，作为优化器的基因/元素集合
    delivery_nos = [n.site_no for n in req.nodes if n.site_no != req.center_no]
    all_target_nos = [req.center_no] + delivery_nos

    dist_matrix, time_matrix, path_matrix = pathfinder.build_all_pairs_matrix(all_target_nos)
    rule_engine = RuleEngine()

    # ---------- Step 3：按请求指定的智能优化算法求解最优站点访问排列 ----------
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

    # ---------- Step 4：对最优排列做最终解码，生成各车详细路线与时间表 ----------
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

    # ---------- Step 5：调用产生式规则引擎生成最终可解释校验报告 ----------
    vehicles_map = {v.vehicle_id: v for v in req.vehicles}
    rule_report = rule_engine.evaluate(routes, nodes_map, vehicles_map, dist_matrix=dist_matrix)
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
