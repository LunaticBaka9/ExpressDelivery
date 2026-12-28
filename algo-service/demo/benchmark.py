"""规模实验、CSV/JSON序列化和完整答辩材料导出。"""
from __future__ import annotations

import csv
from datetime import datetime
import json
from pathlib import Path
import statistics
from typing import Dict, Iterable, List

from .datasets import Scenario, get_dataset, scenario_to_dict
from .runner import ALGORITHMS, AlgorithmResult, prepare_scenario, run_algorithm, run_comparison
from .visualization import (make_convergence_figure, make_network_figure,
                            make_route_comparison_figure, make_scale_figure, save_figure)


def result_to_dict(result: AlgorithmResult, include_routes: bool = True) -> dict:
    data = {
        "algorithm": result.algorithm, "dataset_title": result.dataset_title,
        "best_order": result.best_order, "history": result.history,
        "total_distance": result.total_distance, "total_time_min": result.total_time_min,
        "penalty": result.penalty, "fitness_cost": result.fitness_cost,
        "feasible": result.feasible, "violations": result.violations,
        "trip_count": result.trip_count, "solve_time_ms": result.solve_time_ms,
        "full_time_ms": result.full_time_ms, "prepare_ms": result.prepare_ms,
        "end_to_end_ms": result.end_to_end_ms, "traffic_factor": result.traffic_factor,
        "capacity": result.capacity, "speed": result.speed,
        "generations": result.generations, "iterations": result.iterations,
        "improvement_vs_greedy_percent": result.improvement_vs_greedy,
    }
    if include_routes:
        data["routes"] = [r.model_dump() for r in result.routes]
    return data


def comparison_rows(results: Dict[str, AlgorithmResult]) -> List[dict]:
    return [{
        "算法": r.algorithm, "总距离_km": r.total_distance, "配送时间_min": r.total_time_min,
        "惩罚": r.penalty, "综合代价": r.fitness_cost, "求解时间_ms": r.solve_time_ms,
        "完整求解与解码_ms": r.full_time_ms, "配送趟次": r.trip_count,
        "相对贪心改善率_percent": r.improvement_vs_greedy if r.improvement_vs_greedy is not None else "基准为0，未定义",
        "硬约束可行": r.feasible,
    } for r in results.values()]


def write_csv(path: Path | str, rows: List[dict]) -> Path:
    target = Path(path); target.parent.mkdir(parents=True, exist_ok=True)
    if not rows:
        raise ValueError("没有可导出的实验记录")
    with target.open("w", encoding="utf-8-sig", newline="") as file:
        writer = csv.DictWriter(file, fieldnames=list(rows[0])); writer.writeheader(); writer.writerows(rows)
    return target


def write_json(path: Path | str, payload: dict) -> Path:
    target = Path(path); target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    return target


def run_scale_experiment(sizes: Iterable[int] = (10, 20, 30, 50), repeats: int = 3,
                         generations: int = 60, iterations: int = 200,
                         capacity: float | None = None, speed: float | None = None) -> dict:
    """同一规模只预计算一次；固定种子下重复仅评估计时波动。"""
    if not 1 <= repeats <= 5:
        raise ValueError("每组重复次数须在1～5之间")
    sizes = list(sizes)
    if not sizes:
        raise ValueError("至少选择一个实验规模")
    rows, raw_runs = [], []
    for size in sizes:
        scenario = get_dataset("C", size)
        actual_speed = scenario.default_speed if speed is None else speed
        actual_capacity = scenario.default_capacity if capacity is None else capacity
        prepared = prepare_scenario(scenario, speed=actual_speed, enable_prediction=False)
        for alg in ALGORITHMS:
            runs = [run_algorithm(prepared, alg, capacity=actual_capacity, speed=actual_speed,
                                  generations=generations, iterations=iterations) for _ in range(repeats)]
            raw_runs.extend({"task_count": size, **result_to_dict(r, include_routes=False)} for r in runs)
            last = runs[-1]
            rows.append({
                "task_count": size, "algorithm": alg, "repeats": repeats,
                "prepare_ms_once": prepared.prepare_ms,
                "mean_solve_ms": statistics.mean(r.solve_time_ms for r in runs),
                "stdev_solve_ms": statistics.stdev(r.solve_time_ms for r in runs) if repeats > 1 else 0.0,
                "mean_full_ms": statistics.mean(r.full_time_ms for r in runs),
                "total_distance": last.total_distance, "total_time_min": last.total_time_min,
                "penalty": last.penalty, "fitness_cost": last.fitness_cost, "trip_count": last.trip_count,
            })
    for size in {r["task_count"] for r in rows}:
        group = [r for r in rows if r["task_count"] == size]
        base = next(r["fitness_cost"] for r in group if r["algorithm"] == "GREEDY")
        for row in group:
            row["improvement_vs_greedy_percent"] = ((base-row["fitness_cost"])/base*100) if abs(base) > 1e-12 else None
    return {"rows": rows, "runs": raw_runs,
            "note": "固定数据与算法种子42；重复运行只用于评估计时波动，不是独立随机实验。公共矩阵预计算不计入求解耗时。"}


def export_bundle(output_dir: Path | str, classroom: Scenario, search_result: dict,
                  scenario: Scenario, results: Dict[str, AlgorithmResult], parameters: dict) -> List[Path]:
    output = Path(output_dir); output.mkdir(parents=True, exist_ok=True)
    files = [
        save_figure(make_network_figure(classroom, title="课堂案例原始无向加权图"), output / "01_原始路网图.png"),
        save_figure(make_network_figure(classroom, path=search_result["path"], title="Dijkstra最短路径：A→B→C→D（5km）"), output / "02_Dijkstra最短路径图.png"),
        save_figure(make_route_comparison_figure(scenario, results), output / "03_三种算法路线对比图.png"),
        save_figure(make_convergence_figure(results), output / "04_GA_SA收敛曲线.png"),
        write_csv(output / "05_算法实验对比.csv", comparison_rows(results)),
    ]
    search_payload = {k: v for k, v in search_result.items() if k != "pathfinder"}
    search_payload["segments"] = [s.model_dump() for s in search_result["segments"]]
    search_payload["summary"] = search_result["summary"].model_dump()
    payload = {
        "metadata": {"created_at": datetime.now().astimezone().isoformat(),
                     "source": "直接调用app现有算法；未使用HTTP、数据库或外部服务"},
        "classroom_scenario": scenario_to_dict(classroom), "dijkstra": search_payload,
        "scenario": scenario_to_dict(scenario), "parameters": parameters,
        "results": {alg: result_to_dict(result) for alg, result in results.items()},
        "comparison_rows": comparison_rows(results),
    }
    files.append(write_json(output / "06_原始实验数据.json", payload))
    return files


def export_scale_bundle(output_dir: Path | str, experiment: dict) -> List[Path]:
    output = Path(output_dir); output.mkdir(parents=True, exist_ok=True)
    return [
        write_csv(output / "07_规模实验对比.csv", experiment["rows"]),
        write_json(output / "08_规模实验原始数据.json", experiment),
        save_figure(make_scale_figure(experiment["rows"]), output / "09_规模实验分析图.png"),
    ]
