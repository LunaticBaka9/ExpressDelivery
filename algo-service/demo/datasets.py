"""可复现的内置演示数据；每次返回独立对象，封路修改只影响内存副本。"""
from __future__ import annotations

from dataclasses import dataclass
import math
import random
from typing import Dict, List, Optional

from app.schemas import EdgeDTO, NodeDTO


@dataclass
class Scenario:
    key: str
    title: str
    description: str
    center_no: str
    nodes: List[NodeDTO]
    edges: List[EdgeDTO]
    default_capacity: float = 70.0
    default_speed: float = 0.5
    seed: Optional[int] = None

    @property
    def delivery_nos(self) -> List[str]:
        return [n.site_no for n in self.nodes if n.site_no != self.center_no and n.demand > 0]

    def clone(self) -> "Scenario":
        return Scenario(self.key, self.title, self.description, self.center_no,
                        [n.model_copy(deep=True) for n in self.nodes],
                        [e.model_copy(deep=True) for e in self.edges],
                        self.default_capacity, self.default_speed, self.seed)


def _node(no: str, name: str, x: float, y: float, *, center: bool = False,
          demand: int = 1, weight: float = 0.0, priority: int = 1,
          earliest: int = 0, latest: int = 1440, service: float = 5.0) -> NodeDTO:
    return NodeDTO(site_no=no, site_name=name,
                   site_type="CENTER" if center else ("HUB" if demand == 0 else "DELIVERY_POINT"),
                   coord_x=x, coord_y=y, coord_type="SIMULATED", demand=demand,
                   weight=weight, priority=priority, earliest_minute=earliest,
                   latest_minute=latest, service_min=service)


def _edge(a: str, b: str, distance: float, status: int = 1) -> EdgeDTO:
    return EdgeDTO(from_no=a, to_no=b, distance=distance, status=status, traffic_factor=1.0)


def make_classroom() -> Scenario:
    nodes = [
        _node("A", "配送中心", 0, 0, center=True, demand=0, service=0),
        _node("B", "配送站B", 2, 0, weight=10),
        _node("C", "配送站C", 3, 1, weight=10),
        _node("D", "配送站D", 5, 3, weight=10),
    ]
    edges = [_edge("A", "B", 2), _edge("A", "C", 6), _edge("B", "C", 1),
             _edge("B", "D", 5), _edge("C", "D", 2)]
    return Scenario("A", "数据集A：课堂手算案例", "固定数据：Dijkstra 从 A 到 D 应为 A→B→C→D，总距离 5 km。",
                    "A", nodes, edges, default_capacity=100.0)


def make_small() -> Scenario:
    nodes = [
        _node("A", "中心仓库", 0, 0, center=True, demand=0, service=0),
        _node("H", "中转站H（不卸货）", 2, 0, demand=0, weight=0, service=0),
        _node("B1", "东湖一站", 4, 2, demand=3, weight=25, priority=3, service=8),
        _node("B2", "东湖二站", 6, 0, demand=2, weight=30, priority=2, service=8),
        _node("C1", "北苑一站", 0, 3, demand=2, weight=20, priority=1, service=6),
        _node("C2", "北苑二站", -2, 4, demand=4, weight=15, priority=2, service=6),
        _node("D1", "西城站", -4, 0, demand=2, weight=25, priority=1, service=7),
        _node("E1", "南苑一站", -2, -3, demand=3, weight=20, priority=3, service=7),
        _node("E2", "南苑二站", 2, -3, demand=2, weight=30, priority=1, service=6),
        _node("F1", "临港站", 5, -3, demand=3, weight=25, priority=2, service=8),
    ]
    edges = [
        _edge("A", "H", 1.5), _edge("H", "B1", 2.0), _edge("B1", "B2", 2.2),
        _edge("H", "B2", 3.5), _edge("A", "C1", 2.5), _edge("C1", "C2", 1.8),
        _edge("C2", "D1", 2.4), _edge("D1", "E1", 2.0), _edge("E1", "E2", 1.6),
        _edge("E2", "A", 2.2), _edge("E2", "F1", 3.0), _edge("F1", "B2", 2.0),
        _edge("C1", "E1", 3.2), _edge("H", "E2", 2.4), _edge("H", "F1", 4.0),
    ]
    return Scenario("B", "数据集B：小规模多趟配送", "固定数据：8个卸货任务+1个零需求中转站；容量70kg，预测默认关闭。",
                    "A", nodes, edges, default_capacity=70.0)


def make_scale(task_count: int) -> Scenario:
    if task_count not in (10, 20, 30, 50):
        raise ValueError("规模实验仅支持10、20、30、50个配送任务")
    seed = 4200 + task_count
    rng = random.Random(seed)
    nodes = [_node("C", "模拟配送中心", 0, 0, center=True, demand=0, service=0)]
    for i in range(1, task_count + 1):
        nodes.append(_node(f"P{i:02d}", f"模拟点{i:02d}", rng.uniform(-12, 12), rng.uniform(-10, 10),
                           demand=rng.randint(1, 4), weight=rng.randint(10, 25),
                           priority=rng.randint(1, 3), service=5))
    pairs = set()
    for i in range(1, task_count):
        pairs.add((f"P{i:02d}", f"P{i+1:02d}"))
    pairs.add((f"P{task_count:02d}", "P01"))
    for i in range(1, task_count + 1, 4):
        pairs.add(("C", f"P{i:02d}"))
    while len(pairs) < task_count + task_count // 2:
        a, b = rng.sample([n.site_no for n in nodes], 2)
        pairs.add(tuple(sorted((a, b))))
    by_no = {n.site_no: n for n in nodes}
    edges = []
    for a, b in sorted(pairs):
        na, nb = by_no[a], by_no[b]
        distance = max(0.1, round(math.hypot(na.coord_x - nb.coord_x, na.coord_y - nb.coord_y), 2))
        edges.append(_edge(a, b, distance))
    return Scenario("C", f"数据集C：{task_count}个模拟配送任务",
                    f"随机模拟数据，seed={seed}；环形骨干保证连通，容量65kg，仅用于性能与规模分析。",
                    "C", nodes, edges, default_capacity=65.0, seed=seed)


DATASET_LABELS: Dict[str, str] = {
    "A": "A 课堂手算（4节点）", "B": "B 小规模多趟配送（8任务+中转）", "C": "C 模拟规模实验",
}


def get_dataset(key: str, task_count: int = 20) -> Scenario:
    if key == "A":
        return make_classroom()
    if key == "B":
        return make_small()
    if key == "C":
        return make_scale(task_count)
    raise KeyError(f"未知数据集：{key}")


def scenario_to_dict(scenario: Scenario) -> dict:
    return {
        "key": scenario.key, "title": scenario.title, "description": scenario.description,
        "center_no": scenario.center_no, "default_capacity": scenario.default_capacity,
        "default_speed": scenario.default_speed, "seed": scenario.seed,
        "delivery_nos": scenario.delivery_nos,
        "nodes": [n.model_dump() for n in scenario.nodes],
        "edges": [e.model_dump() for e in scenario.edges],
    }
