"""可复现的内置演示数据；每次返回独立对象，封路修改只影响内存副本。"""

from __future__ import annotations

from dataclasses import dataclass

from app.schemas import EdgeDTO, NodeDTO


@dataclass
class Scenario:
    key: str
    title: str
    description: str
    center_no: str
    nodes: list[NodeDTO]
    edges: list[EdgeDTO]
    default_capacity: float = 70.0
    default_speed: float = 0.5


def _node(
    no: str,
    name: str,
    x: float,
    y: float,
    *,
    center: bool = False,
    demand: int = 1,
    weight: float = 0.0,
    priority: int = 1,
    earliest: int = 0,
    latest: int = 1440,
    service: float = 5.0,
) -> NodeDTO:
    return NodeDTO(
        site_no=no,
        site_name=name,
        site_type="CENTER" if center else ("HUB" if demand == 0 else "DELIVERY_POINT"),
        coord_x=x,
        coord_y=y,
        coord_type="SIMULATED",
        demand=demand,
        weight=weight,
        priority=priority,
        earliest_minute=earliest,
        latest_minute=latest,
        service_min=service,
    )


def _edge(a: str, b: str, distance: float, status: int = 1) -> EdgeDTO:
    return EdgeDTO(
        from_no=a, to_no=b, distance=distance, status=status, traffic_factor=1.0
    )


def make_classroom() -> Scenario:
    nodes = [
        _node("A", "配送中心", 0, 0, center=True, demand=0, service=0),
        _node("B", "配送站B", 2, -1, weight=10),
        _node("C", "配送站C", 2, 1, weight=10),
        _node("D", "配送站D", 4, 0, weight=10),
    ]
    edges = [
        _edge("A", "B", 2),
        _edge("A", "C", 6),
        _edge("B", "C", 1),
        _edge("B", "D", 5),
        _edge("C", "D", 2),
    ]
    return Scenario(
        "A",
        "数据集A：课堂手算案例",
        "固定数据：Dijkstra 从 A 到 D 应为 A→B→C→D，总距离 5 km。",
        "A",
        nodes,
        edges,
        default_capacity=100.0,
    )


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
        _edge("A", "H", 1.5),
        _edge("H", "B1", 2.0),
        _edge("B1", "B2", 2.2),
        _edge("H", "B2", 3.5),
        _edge("A", "C1", 2.5),
        _edge("C1", "C2", 1.8),
        _edge("C2", "D1", 2.4),
        _edge("D1", "E1", 2.0),
        _edge("E1", "E2", 1.6),
        _edge("E2", "A", 2.2),
        _edge("E2", "F1", 3.0),
        _edge("F1", "B2", 2.0),
        _edge("C1", "E1", 3.2),
        _edge("H", "E2", 2.4),
        _edge("H", "F1", 4.0),
    ]
    return Scenario(
        "B",
        "数据集B：小规模多趟配送",
        "固定数据：8个卸货任务+1个零需求中转站；容量70kg，预测默认关闭。",
        "A",
        nodes,
        edges,
        default_capacity=70.0,
    )
