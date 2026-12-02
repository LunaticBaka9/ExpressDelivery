from fastapi.testclient import TestClient
from app.main import app

client = TestClient(app)

SAMPLE_NODES = [
    {"site_no": "A01", "site_name": "中心仓库", "site_type": "CENTER", "coord_x": 0, "coord_y": 0, "weight": 0},
    {"site_no": "B01", "site_name": "北区站", "site_type": "DELIVERY_POINT", "coord_x": 2, "coord_y": 3, "weight": 20, "priority": 3, "latest_minute": 120},
    {"site_no": "C01", "site_name": "南区站", "site_type": "DELIVERY_POINT", "coord_x": 3, "coord_y": -1, "weight": 30, "priority": 2, "latest_minute": 180},
    {"site_no": "D01", "site_name": "东城站", "site_type": "DELIVERY_POINT", "coord_x": 6, "coord_y": 2, "weight": 25, "priority": 1, "latest_minute": 240},
]

SAMPLE_EDGES = [
    {"from_no": "A01", "to_no": "B01", "distance": 4.0},
    {"from_no": "A01", "to_no": "C01", "distance": 3.0},
    {"from_no": "B01", "to_no": "C01", "distance": 2.0},
    {"from_no": "B01", "to_no": "D01", "distance": 5.0},
    {"from_no": "C01", "to_no": "D01", "distance": 4.0},
]


def test_health():
    res = client.get("/health")
    assert res.status_code == 200
    assert res.json()["status"] == "ok"


def test_search_dijkstra_and_astar():
    for algo in ("dijkstra", "astar"):
        res = client.post(
            "/api/algo/search",
            json={
                "nodes": SAMPLE_NODES,
                "edges": SAMPLE_EDGES,
                "start_no": "A01",
                "end_no": "D01",
                "algorithm": algo,
            },
        )
        assert res.status_code == 200
        body = res.json()
        assert body["reachable"] is True
        assert body["path"] == ["A01", "C01", "D01"]
        assert body["total_distance"] == 7.0


def test_plan_ga_and_sa():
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
        assert body["rule_report"]["feasible"] is True
