from fastapi.testclient import TestClient
from app.main import app
from app.schemas import EdgeDTO, NodeDTO
from app.search.pathfinder import PathFinder

client = TestClient(app)

SAMPLE_NODES = [
    {"site_no": "A01", "site_name": "中心仓库", "site_type": "CENTER", "coord_x": 0, "coord_y": 0, "weight": 0},
    {"site_no": "B01", "site_name": "北区站", "site_type": "DELIVERY_POINT", "coord_x": 2, "coord_y": 3, "weight": 20, "priority": 3, "latest_minute": 120},
    {"site_no": "C01", "site_name": "南区站", "site_type": "DELIVERY_POINT", "coord_x": 3, "coord_y": -1, "weight": 30, "priority": 2, "latest_minute": 180},
    {"site_no": "D01", "site_name": "东城站", "site_type": "DELIVERY_POINT", "coord_x": 6, "coord_y": 2, "weight": 25, "priority": 1, "latest_minute": 240},
    {"site_no": "E01", "site_name": "临港站", "site_type": "DELIVERY_POINT", "coord_x": 9, "coord_y": 2, "weight": 15, "priority": 1, "latest_minute": 300},
]

# 稀疏无向图：A01 不直连 D01 / E01，必须经由中转节点到达
SAMPLE_EDGES = [
    {"from_no": "A01", "to_no": "B01", "distance": 4.0, "status": 1},
    {"from_no": "A01", "to_no": "C01", "distance": 3.0, "status": 1},
    {"from_no": "B01", "to_no": "C01", "distance": 2.0, "status": 1},
    {"from_no": "B01", "to_no": "D01", "distance": 5.0, "status": 1},
    {"from_no": "C01", "to_no": "D01", "distance": 4.0, "status": 1},
    {"from_no": "D01", "to_no": "E01", "distance": 3.0, "status": 1},
]


def test_health():
    res = client.get("/health")
    assert res.status_code == 200
    assert res.json()["status"] == "ok"


def test_undirected_matrix_symmetry_and_connectivity():
    nodes = [NodeDTO(**n) for n in SAMPLE_NODES]
    # 即使传入 bidirectional=False，也必须按纯双向无向图对称建模
    edges = [EdgeDTO(**{**e, "bidirectional": False}) for e in SAMPLE_EDGES]
    pf = PathFinder(nodes, edges)
    assert pf.is_matrix_symmetric() is True
    assert pf.is_connected("bfs") is True
    assert pf.is_connected("dfs") is True
    # E01 -> A01 与 A01 -> E01 完全对称
    ok_fwd, path_fwd, d_fwd, _, _ = pf.shortest_path("A01", "E01", "dijkstra")
    ok_rev, path_rev, d_rev, _, _ = pf.shortest_path("E01", "A01", "dijkstra")
    assert ok_fwd and ok_rev
    assert d_fwd == d_rev == 10.0
    assert path_fwd == ["A01", "C01", "D01", "E01"]
    assert path_rev == ["E01", "D01", "C01", "A01"]


def test_search_dijkstra_and_astar_multi_hop():
    for algo in ("dijkstra", "astar"):
        res = client.post(
            "/api/algo/search",
            json={
                "nodes": SAMPLE_NODES,
                "edges": SAMPLE_EDGES,
                "start_no": "A01",
                "end_no": "E01",
                "algorithm": algo,
            },
        )
        assert res.status_code == 200
        body = res.json()
        assert body["reachable"] is True
        assert body["path"] == ["A01", "C01", "D01", "E01"]
        assert body["transit_nodes"] == ["C01", "D01"]
        assert body["hop_count"] == 3
        assert body["total_distance"] == 10.0
        assert len(body["edge_segments"]) == 3
        assert body["graph_summary"]["matrix_symmetric"] is True


def test_closed_road_detour_and_unreachable():
    # 将 C01-D01 封路（status=0），应自动绕行 A01 -> B01 -> D01 -> E01（总距 12km）
    detour_edges = [
        {**e, "status": 0} if {e["from_no"], e["to_no"]} == {"C01", "D01"} else e
        for e in SAMPLE_EDGES
    ]
    res = client.post(
        "/api/algo/search",
        json={
            "nodes": SAMPLE_NODES,
            "edges": detour_edges,
            "start_no": "A01",
            "end_no": "E01",
            "algorithm": "astar",
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["reachable"] is True
    assert body["path"] == ["A01", "B01", "D01", "E01"]
    assert body["total_distance"] == 12.0
    assert body["graph_summary"]["closed_edge_count"] == 1

    # 将 D01-E01 也封路，导致 E01 彻底不可达
    blocked_edges = [
        {**e, "status": 0} if {e["from_no"], e["to_no"]} == {"D01", "E01"} else e
        for e in detour_edges
    ]
    conn_res = client.post(
        "/api/algo/connectivity",
        json={"nodes": SAMPLE_NODES, "edges": blocked_edges, "center_no": "A01", "traversal": "bfs"},
    )
    assert conn_res.status_code == 200
    conn_body = conn_res.json()
    assert conn_body["connected"] is False
    assert conn_body["unreachable_sites"] == ["E01"]
    assert conn_body["isolated_sites"] == ["E01"]

    unreachable_search = client.post(
        "/api/algo/search",
        json={
            "nodes": SAMPLE_NODES,
            "edges": blocked_edges,
            "start_no": "A01",
            "end_no": "E01",
            "algorithm": "dijkstra",
        },
    )
    assert unreachable_search.status_code == 200
    assert unreachable_search.json()["reachable"] is False


def test_plan_ga_and_sa_with_sparse_undirected_graph():
    for algo in ("GA", "SA", "GREEDY"):
        res = client.post(
            "/api/algo/plan",
            json={
                "center_no": "A01",
                "nodes": SAMPLE_NODES,
                "edges": SAMPLE_EDGES,
                "vehicles": [{"vehicle_id": "V1", "max_load": 100.0}],
                "algorithm": algo,
                "env_features": {"hour_of_day": 8, "weather": "RAINY", "is_weekend": False},
            },
        )
        assert res.status_code == 200
        body = res.json()
        assert body["algorithm"] == algo
        assert body["total_distance"] > 0
        assert body["predicted_traffic_factor"] > 1.0
        assert len(body["routes"]) == 1
        # full_path 展开了中转节点，应长于 stop_sequence
        assert len(body["routes"][0]["full_path"]) >= len(body["routes"][0]["stop_sequence"])
        assert body["rule_report"]["feasible"] is True
        assert body["graph_summary"]["connected"] is True


def test_plan_reports_hard_violation_when_road_blocked():
    blocked_edges = [
        {**e, "status": 0} if {e["from_no"], e["to_no"]} == {"D01", "E01"} else e
        for e in SAMPLE_EDGES
    ]
    res = client.post(
        "/api/algo/plan",
        json={
            "center_no": "A01",
            "nodes": SAMPLE_NODES,
            "edges": blocked_edges,
            "vehicles": [{"vehicle_id": "V1", "max_load": 100.0}],
            "algorithm": "GA",
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["rule_report"]["feasible"] is False
    assert any(v["rule_name"] == "ROUTE_UNREACHABLE" for v in body["rule_report"]["violations"])
