#!/usr/bin/env python3
"""独立算法答辩入口：.venv/bin/python demo.py 或 .venv/bin/python demo.py --cli"""
from __future__ import annotations

import argparse
import os
from pathlib import Path
import sys

BASE_DIR = Path(__file__).resolve().parent
if str(BASE_DIR) not in sys.path:
    sys.path.insert(0, str(BASE_DIR))


def _parser():
    parser = argparse.ArgumentParser(description="快递配送算法独立演示，无需启动任何外部服务")
    parser.add_argument("--cli", action="store_true", help="终端备用模式，不打开GUI")
    parser.add_argument("--export", action="store_true", help="CLI同时导出PNG/CSV/JSON到demo/output")
    parser.add_argument("--scale", nargs="*", type=int, choices=[10, 20, 30, 50], help="可选规模实验")
    parser.add_argument("--repeats", type=int, default=3, help="规模实验每组计时次数，默认3")
    parser.add_argument("--generations", type=int, default=60, help="GA进化代数，默认60")
    parser.add_argument("--iterations", type=int, default=200, help="SA迭代次数，默认200")
    parser.add_argument("--output", type=Path, default=BASE_DIR / "demo" / "output", help="导出目录")
    parser.add_argument("--gui-smoke", action="store_true", help=argparse.SUPPRESS)
    return parser


def run_cli(args) -> int:
    import matplotlib
    matplotlib.use("Agg")
    from demo.benchmark import export_bundle, export_scale_bundle, run_scale_experiment
    from demo.datasets import get_dataset
    from demo.runner import HARDCODED_PARAMETERS, prepare_scenario, run_comparison, search_shortest_path

    classroom = get_dataset("A")
    print("=" * 72)
    print("1. 课堂手算路网")
    print(classroom.description)
    print(f"顶点：{len(classroom.nodes)}；无向道路：{len(classroom.edges)}；中心：{classroom.center_no}")
    search = search_shortest_path(classroom, "A", "D", 0.5, "dijkstra")
    print("\n2. Dijkstra 最短路径")
    print(f"路径：{' → '.join(search['path'])}")
    print(f"总距离：{search['distance']:.3f} km；预计耗时：{search['time_min']:.2f} min")
    assert search["reachable"] and search["path"] == ["A", "B", "C", "D"] and search["distance"] == 5.0

    scenario = get_dataset("B")
    print("\n" + "=" * 72)
    print("3. 小规模多趟配送路网")
    print(scenario.description)
    print(f"顶点：{len(scenario.nodes)}；道路：{len(scenario.edges)}；有效任务：{len(scenario.delivery_nos)}")
    prepared = prepare_scenario(scenario, speed=scenario.default_speed, enable_prediction=False)
    print(f"公共全点对矩阵预计算：{prepared.prepare_ms:.3f} ms（不计入各算法求解耗时）")
    results = run_comparison(prepared, capacity=scenario.default_capacity, speed=scenario.default_speed,
                             generations=args.generations, iterations=args.iterations)
    print("\n4. Greedy / GA / SA 真实算法对比（预测关闭）")
    header = f"{'算法':<9}{'距离km':>10}{'时间min':>11}{'惩罚':>8}{'综合代价':>11}{'求解ms':>11}{'趟次':>6}{'改善率%':>10}"
    print(header); print("-" * len(header))
    for alg, r in results.items():
        improvement = "—" if r.improvement_vs_greedy is None else f"{r.improvement_vs_greedy:.2f}"
        print(f"{alg:<9}{r.total_distance:>10.3f}{r.total_time_min:>11.2f}{r.penalty:>8.2f}"
              f"{r.fitness_cost:>11.2f}{r.solve_time_ms:>11.3f}{r.trip_count:>6d}{improvement:>10}")
        print(f"  访问顺序：{' → '.join(r.best_order)}")
        for route in r.routes:
            print(f"  {route.vehicle_id}：{route.total_load:g}/{r.capacity:g}kg；卸货={' → '.join(route.stop_sequence)}")
        zero_in_full = any("H" in route.full_path and "H" not in route.stop_sequence for route in r.routes)
        print(f"  零需求H仅作途经（本算法存在示例）：{zero_in_full}")

    if args.export:
        files = export_bundle(args.output, classroom, search, scenario, results, {
            "capacity": scenario.default_capacity, "speed": scenario.default_speed,
            "generations": args.generations, "iterations": args.iterations,
            "enable_prediction": False, "hardcoded": HARDCODED_PARAMETERS,
        })
        print("\n5. 已导出答辩材料")
        for file in files:
            print(f"- {file}")

    if args.scale:
        print("\n" + "=" * 72)
        print("6. 可选规模实验（固定种子，重复仅测计时波动）")
        experiment = run_scale_experiment(args.scale, args.repeats, args.generations, args.iterations)
        for row in experiment["rows"]:
            improvement = row["improvement_vs_greedy_percent"]
            print(f"n={row['task_count']:>2} {row['algorithm']:<7} 平均求解={row['mean_solve_ms']:>9.3f}ms "
                  f"代价={row['fitness_cost']:>9.2f} 改善率={'—' if improvement is None else f'{improvement:.2f}%'}")
        if args.export:
            for file in export_scale_bundle(args.output, experiment):
                print(f"- {file}")
    print("\n完成：所有结果均直接来自 app 现有算法，未使用HTTP或外部服务。")
    return 0


def main(argv=None) -> int:
    args = _parser().parse_args(argv)
    try:
        if args.cli:
            return run_cli(args)
        if args.scale:
            print("提示：--scale仅与--cli一起使用；GUI中请进入第4页运行规模实验。")
        from demo.ui import run_gui
        return run_gui(smoke=args.gui_smoke or os.environ.get("DEMO_GUI_SMOKE") == "1")
    except (ValueError, KeyError) as exc:
        print(f"输入错误：{exc}", file=sys.stderr)
        return 2
    except Exception as exc:
        print(f"演示程序运行失败：{exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
