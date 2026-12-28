"""直接调用项目原有算法，统一准备矩阵、计时和整理真实运行结果。"""
from __future__ import annotations

from dataclasses import dataclass
import time
from typing import Dict, List, Optional, Tuple

from app.optimize.solvers import decode_and_evaluate, solve_ga, solve_greedy, solve_sa
from app.pipeline.planner import run_delivery_plan
from app.predict.predictor import predictor
from app.rules.rule_engine import RuleEngine
from app.schemas import EnvFeaturesDTO, PlanRequest, PlanResponse, VehicleRouteResult
from app.search.pathfinder import PathFinder
from .datasets import Scenario

ALGORITHMS = ("GREEDY", "GA", "SA")
ALGORITHM_LABELS = {"GREEDY": "贪心 Greedy", "GA": "遗传算法 GA", "SA": "模拟退火 SA"}
HARDCODED_PARAMETERS = {
    "GA种群数量": 24, "GA精英比例": "25%（至少2个）", "GA交换变异率": 0.25,
    "SA初始温度": 100.0, "SA降温系数": 0.97, "随机种子": 42,
}


@dataclass
class PreparedScenario:
    scenario: Scenario
    pathfinder: PathFinder
    nodes_map: dict
    delivery_nos: List[str]
    dist_matrix: Dict[Tuple[str, str], float]
    time_matrix: Dict[Tuple[str, str], float]
    path_matrix: Dict[Tuple[str, str], List[str]]
    traffic_factor: float
    prepare_ms: float


@dataclass
class AlgorithmResult:
    algorithm: str
    dataset_title: str
    best_order: List[str]
    history: List[float]
    total_distance: float
    total_time_min: float
    penalty: float
    fitness_cost: float
    routes: List[VehicleRouteResult]
    feasible: bool
    violations: List[dict]
    solve_time_ms: float
    full_time_ms: float
    prepare_ms: float
    traffic_factor: float
    capacity: float
    speed: float
    generations: int
    iterations: int
    improvement_vs_greedy: Optional[float] = None

    @property
    def trip_count(self) -> int:
        return len(self.routes)

    @property
    def end_to_end_ms(self) -> float:
        return self.prepare_ms + self.full_time_ms


def search_shortest_path(scenario: Scenario, start_no: str, end_no: str,
                         speed: float = 0.5, algorithm: str = "dijkstra") -> dict:
    if speed <= 0:
        raise ValueError("平均车速必须大于0")
    pf = PathFinder(scenario.nodes, scenario.edges, default_speed_km_per_min=speed)
    started = time.perf_counter()
    reachable, path, distance, time_min, segments = pf.shortest_path(start_no, end_no, algorithm)
    elapsed_ms = (time.perf_counter() - started) * 1000
    return {"reachable": reachable, "algorithm": algorithm, "path": path,
            "distance": distance, "time_min": time_min, "segments": segments,
            "elapsed_ms": elapsed_ms, "summary": pf.summarize_graph(start_no=start_no), "pathfinder": pf}


def prepare_scenario(scenario: Scenario, *, speed: float = 0.5,
                     enable_prediction: bool = False) -> PreparedScenario:
    if speed <= 0:
        raise ValueError("平均车速必须大于0")
    started = time.perf_counter()
    traffic = predictor.predict_traffic_factor(EnvFeaturesDTO()) if enable_prediction else 1.0
    pf = PathFinder(scenario.nodes, scenario.edges, traffic_factor=traffic,
                    default_speed_km_per_min=speed)
    targets = [n.site_no for n in scenario.nodes]
    dist, times, paths = pf.build_all_pairs_matrix(targets)
    prepare_ms = (time.perf_counter() - started) * 1000
    unreachable = [no for no in scenario.delivery_nos if dist.get((scenario.center_no, no), 1e9) >= 1e8]
    if unreachable:
        raise ValueError("有配送需求的站点不可达：" + "、".join(unreachable))
    return PreparedScenario(scenario, pf, {n.site_no: n for n in scenario.nodes},
                            list(scenario.delivery_nos), dist, times, paths, traffic, prepare_ms)


def run_algorithm(prepared: PreparedScenario, algorithm: str, *, capacity: float,
                  speed: float = 0.5, generations: int = 60, iterations: int = 200) -> AlgorithmResult:
    algorithm = algorithm.upper()
    if algorithm not in ALGORITHMS:
        raise ValueError(f"不支持的算法：{algorithm}")
    if capacity <= 0 or speed <= 0:
        raise ValueError("车辆最大载重和平均车速必须大于0")
    if not 10 <= generations <= 500:
        raise ValueError("GA进化代数须在10～500之间")
    if not 20 <= iterations <= 2000:
        raise ValueError("SA迭代次数须在20～2000之间")
    scenario = prepared.scenario
    rule_engine = RuleEngine()
    common = (prepared.delivery_nos, scenario.center_no, prepared.nodes_map, [],
              prepared.dist_matrix, prepared.time_matrix, prepared.path_matrix, rule_engine)
    started = time.perf_counter()
    if algorithm == "GA":
        best_order, history = solve_ga(*common, generations=generations, max_capacity=capacity)
    elif algorithm == "SA":
        best_order, history = solve_sa(*common, iterations=iterations, max_capacity=capacity)
    else:
        best_order, history = solve_greedy(*common, max_capacity=capacity)
    solve_ms = (time.perf_counter() - started) * 1000
    cost, total_dist, total_time, routes = decode_and_evaluate(
        best_order, scenario.center_no, prepared.nodes_map, [], prepared.dist_matrix,
        prepared.time_matrix, prepared.path_matrix, rule_engine, max_capacity=capacity)
    report = rule_engine.evaluate(routes, prepared.nodes_map, {}, dist_matrix=prepared.dist_matrix,
                                  default_max_load=capacity)
    full_ms = (time.perf_counter() - started) * 1000
    return AlgorithmResult(algorithm, scenario.title, list(best_order), list(history), total_dist,
                           total_time, report.total_penalty, cost, routes, report.feasible,
                           [v.model_dump() for v in report.violations], solve_ms, full_ms,
                           prepared.prepare_ms, prepared.traffic_factor, capacity, speed, generations, iterations)


def run_comparison(prepared: PreparedScenario, *, capacity: float, speed: float = 0.5,
                   generations: int = 60, iterations: int = 200) -> Dict[str, AlgorithmResult]:
    results = {alg: run_algorithm(prepared, alg, capacity=capacity, speed=speed,
                                  generations=generations, iterations=iterations) for alg in ALGORITHMS}
    base = results["GREEDY"].fitness_cost
    for result in results.values():
        result.improvement_vs_greedy = ((base-result.fitness_cost)/base*100.0) if abs(base) > 1e-12 else None
    return results


def make_plan_request(prepared: PreparedScenario, algorithm: str, *, capacity: float,
                      speed: float, generations: int = 60, iterations: int = 200,
                      enable_prediction: bool = False) -> PlanRequest:
    return PlanRequest(center_no=prepared.scenario.center_no, nodes=prepared.scenario.nodes,
                       edges=prepared.scenario.edges, max_capacity=capacity, vehicle_speed=speed,
                       algorithm=algorithm, enable_prediction=enable_prediction,
                       ga_generations=generations, sa_iterations=iterations)


def run_reference_pipeline(prepared: PreparedScenario, algorithm: str, **kwargs) -> PlanResponse:
    return run_delivery_plan(make_plan_request(prepared, algorithm, **kwargs))


def matrix_text(prepared: PreparedScenario, kind: str = "distance") -> str:
    names = [n.site_no for n in prepared.scenario.nodes]
    if kind == "path":
        lines = ["全点对最短路径矩阵（含中转节点）", ""]
        for a in names:
            for b in names:
                lines.append(f"{a} → {b}: " + (" → ".join(prepared.path_matrix.get((a, b), [])) or "不可达"))
        return "\n".join(lines)
    matrix = prepared.dist_matrix if kind == "distance" else prepared.time_matrix
    title = "全点对最短距离矩阵（km）" if kind == "distance" else "最短距离路径对应时间矩阵（min）"
    width = 10
    lines = [title, "", "".ljust(8) + "".join(no.rjust(width) for no in names)]
    for a in names:
        cells = []
        for b in names:
            value = matrix.get((a, b), 1e9)
            cells.append(("∞" if value >= 1e8 else f"{value:.2f}").rjust(width))
        lines.append(a.ljust(8) + "".join(cells))
    return "\n".join(lines)
