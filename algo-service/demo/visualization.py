"""Matplotlib 中文绘图；Figure 可嵌入Tkinter，也可离屏保存PNG。"""
from __future__ import annotations

from pathlib import Path
from typing import Dict, List, Optional

import matplotlib
from matplotlib import font_manager
from matplotlib.figure import Figure
from matplotlib.lines import Line2D

from .datasets import Scenario
from .runner import ALGORITHMS, ALGORITHM_LABELS, AlgorithmResult

COLORS = {"GREEDY": "#64748b", "GA": "#2563eb", "SA": "#f59e0b"}
ROUTE_COLORS = ["#2563eb", "#f59e0b", "#16a34a", "#9333ea", "#dc2626", "#0891b2", "#db2777", "#65a30d"]


def configure_chinese_font() -> str:
    candidates = ["Noto Sans CJK SC", "Noto Sans CJK JP", "WenQuanYi Micro Hei",
                  "Microsoft YaHei", "SimHei", "SimSun", "Arial Unicode MS"]
    available = {f.name for f in font_manager.fontManager.ttflist}
    selected = next((name for name in candidates if name in available), "DejaVu Sans")
    matplotlib.rcParams["font.sans-serif"] = [selected, "DejaVu Sans"]
    matplotlib.rcParams["font.family"] = "sans-serif"
    matplotlib.rcParams["axes.unicode_minus"] = False
    matplotlib.rcParams["figure.facecolor"] = "white"
    matplotlib.rcParams["axes.facecolor"] = "white"
    return selected


configure_chinese_font()


def _draw_scenario_ax(ax, scenario: Scenario, *, path: Optional[List[str]] = None,
                      result: Optional[AlgorithmResult] = None, title: str = "无向加权路网") -> None:
    ax.clear()
    positions = {n.site_no: (n.coord_x, n.coord_y) for n in scenario.nodes}
    large = len(positions) > 16
    for edge in scenario.edges:
        if edge.from_no not in positions or edge.to_no not in positions:
            continue
        x1, y1 = positions[edge.from_no]; x2, y2 = positions[edge.to_no]
        closed = edge.status != 1
        ax.plot([x1, x2], [y1, y2], color="#94a3b8" if closed else "#d1d5db",
                linestyle="--" if closed else "-", linewidth=1.4, zorder=1)
        if not large:
            ax.text((x1+x2)/2, (y1+y2)/2, "封路" if closed else f"{edge.distance:g}",
                    fontsize=7.5, color="#64748b", ha="center", va="center", zorder=2,
                    bbox=dict(facecolor="white", edgecolor="none", alpha=.8, pad=.5))
    if path and len(path) > 1:
        for a, b in zip(path, path[1:]):
            x1, y1 = positions[a]; x2, y2 = positions[b]
            ax.plot([x1, x2], [y1, y2], color="#dc2626", linewidth=3.2, zorder=3)
    if result is not None:
        for idx, route in enumerate(result.routes):
            color = ROUTE_COLORS[idx % len(ROUTE_COLORS)]
            for a, b in zip(route.full_path, route.full_path[1:]):
                if a not in positions or b not in positions:
                    continue
                x1, y1 = positions[a]; x2, y2 = positions[b]
                ax.plot([x1, x2], [y1, y2], color=color, linewidth=2.5, alpha=.82, zorder=3)
    for node in scenario.nodes:
        x, y = positions[node.site_no]
        if node.site_no == scenario.center_no:
            ax.scatter([x], [y], s=130 if not large else 70, c="#f97316", edgecolors="white", linewidths=1.4, marker="o", zorder=5)
        elif node.demand == 0:
            ax.scatter([x], [y], s=90 if not large else 55, c="#e2e8f0", edgecolors="#475569", linewidths=1.4, marker="D", zorder=5)
        else:
            ax.scatter([x], [y], s=85 if not large else 45, c="#3b82f6", edgecolors="white", linewidths=1.0, marker="o", zorder=5)
        label = node.site_no if large else f"{node.site_no}\n{node.site_name}"
        ax.text(x+.13, y+.13, label, fontsize=7.5 if large else 8.5, color="#0f172a", zorder=6)
    handles = [
        Line2D([0], [0], marker="o", color="w", markerfacecolor="#f97316", markersize=9, label="配送中心"),
        Line2D([0], [0], marker="o", color="w", markerfacecolor="#3b82f6", markersize=8, label="实际卸货节点"),
        Line2D([0], [0], marker="D", color="w", markerfacecolor="#e2e8f0", markeredgecolor="#475569", markersize=8, label="零需求/途经节点"),
        Line2D([0], [0], color="#d1d5db", lw=1.5, label="普通道路"),
    ]
    if path:
        handles.append(Line2D([0], [0], color="#dc2626", lw=3, label="最短路径"))
    if result is not None:
        handles.extend(Line2D([0], [0], color=ROUTE_COLORS[i % len(ROUTE_COLORS)], lw=2.5,
                              label=f"{r.vehicle_id}（{r.total_load:g}kg）") for i, r in enumerate(result.routes))
    ax.legend(handles=handles, loc="best", fontsize=7.5, framealpha=.92)
    ax.set_title(title, fontsize=12, pad=10)
    ax.set_aspect("equal", adjustable="datalim")
    ax.axis("off")
    ax.margins(.18)


def make_network_figure(scenario: Scenario, path: Optional[List[str]] = None,
                        result: Optional[AlgorithmResult] = None, title: str = "无向加权路网") -> Figure:
    fig = Figure(figsize=(8.2, 6.2), dpi=100)
    _draw_scenario_ax(fig.add_subplot(111), scenario, path=path, result=result, title=title)
    fig.tight_layout()
    return fig


def make_route_comparison_figure(scenario: Scenario, results: Dict[str, AlgorithmResult]) -> Figure:
    fig = Figure(figsize=(14, 4.8), dpi=100)
    for index, alg in enumerate(ALGORITHMS, 1):
        result = results[alg]
        _draw_scenario_ax(fig.add_subplot(1, 3, index), scenario, result=result,
                          title=f"{ALGORITHM_LABELS[alg]}：{result.total_distance:.2f}km，{result.trip_count}趟")
    fig.tight_layout()
    return fig


def make_comparison_figure(results: Dict[str, AlgorithmResult]) -> Figure:
    fig = Figure(figsize=(12.5, 4.1), dpi=100)
    specs = [("综合代价", "fitness_cost"), ("总配送距离 / km", "total_distance"), ("求解耗时 / ms", "solve_time_ms")]
    for index, (title, attr) in enumerate(specs, 1):
        ax = fig.add_subplot(1, 3, index)
        values = [getattr(results[a], attr) for a in ALGORITHMS]
        bars = ax.bar([ALGORITHM_LABELS[a] for a in ALGORITHMS], values,
                      color=[COLORS[a] for a in ALGORITHMS], width=.58)
        ax.set_title(title); ax.grid(axis="y", alpha=.2); ax.tick_params(axis="x", labelsize=8)
        ax.bar_label(bars, fmt="%.2f", fontsize=8, padding=2); ax.margins(y=.16)
    fig.tight_layout()
    return fig


def make_convergence_figure(results: Dict[str, AlgorithmResult]) -> Figure:
    fig = Figure(figsize=(11.5, 4.5), dpi=100)
    greedy = results["GREEDY"].fitness_cost
    for index, alg in enumerate(("GA", "SA"), 1):
        ax = fig.add_subplot(1, 2, index)
        history = results[alg].history
        x = list(range(1, len(history) + 1))
        ax.plot(x, history, color=COLORS[alg], linewidth=2, label=f"{ALGORITHM_LABELS[alg]} 历史最优")
        ax.axhline(greedy, color=COLORS["GREEDY"], linestyle="--", linewidth=1.4, label=f"Greedy基准 {greedy:.2f}")
        ax.scatter([x[-1]], [history[-1]], color="#dc2626", s=24, zorder=4, label=f"最终 {history[-1]:.2f}")
        ax.set_xlabel("进化代数 / 代" if alg == "GA" else "邻域迭代次数 / 次")
        ax.set_ylabel("综合代价（越小越好）"); ax.set_title(ALGORITHM_LABELS[alg]); ax.grid(alpha=.22); ax.legend(fontsize=8)
    fig.suptitle("注意：GA一代与SA一次迭代的计算预算不同，不按相同横坐标比较工作量", fontsize=10)
    fig.tight_layout(rect=(0, 0, 1, .93))
    return fig


def make_scale_figure(rows: List[dict]) -> Figure:
    fig = Figure(figsize=(11.5, 4.4), dpi=100)
    sizes = sorted({r["task_count"] for r in rows})
    for index, (key, ylabel, title) in enumerate([("mean_solve_ms", "平均求解耗时 / ms", "规模—求解耗时"),
                                                   ("fitness_cost", "综合代价", "规模—最终综合代价")], 1):
        ax = fig.add_subplot(1, 2, index)
        for alg in ALGORITHMS:
            subset = [r for r in rows if r["algorithm"] == alg]
            ax.plot([r["task_count"] for r in subset], [r[key] for r in subset], "o-",
                    color=COLORS[alg], label=ALGORITHM_LABELS[alg], linewidth=2)
        ax.set_xticks(sizes); ax.set_xlabel("配送任务数 n"); ax.set_ylabel(ylabel); ax.set_title(title)
        ax.grid(alpha=.22); ax.legend(fontsize=8)
    fig.tight_layout()
    return fig


def save_figure(fig: Figure, path: Path | str, dpi: int = 180) -> Path:
    target = Path(path)
    target.parent.mkdir(parents=True, exist_ok=True)
    fig.savefig(target, dpi=dpi, bbox_inches="tight", facecolor="white")
    return target
