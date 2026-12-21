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


def test_plan_rejects_unreachable_demand_site():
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
    assert res.status_code == 400
    assert "E01" in res.json()["detail"]
    assert "不可达" in res.json()["detail"]


def test_route_linked_list_pointer_operations_and_adjust_api():
    from app.datastructure.route_linked_list import DeliveryRouteLinkedList, RouteStopNode

    nodes_map = {n["site_no"]: NodeDTO(**n) for n in SAMPLE_NODES}
    ll = DeliveryRouteLinkedList("V1")
    assert ll.is_empty()

    # 空链表头插与尾插边界
    ll.insert_head(RouteStopNode.from_node_dto(nodes_map["A01"]))
    assert ll.head is ll.tail and ll.size == 1
    ll.append(RouteStopNode.from_node_dto(nodes_map["B01"]))
    ll.append(RouteStopNode.from_node_dto(nodes_map["C01"]))
    ll.append(RouteStopNode.from_node_dto(nodes_map["A01"]))
    assert ll.to_stop_sequence() == ["A01", "B01", "C01", "A01"]

    # 临时插单、调序、撤单
    ll.insert_after("B01", RouteStopNode.from_node_dto(nodes_map["D01"]))
    assert ll.to_stop_sequence() == ["A01", "B01", "D01", "C01", "A01"]
    assert ll.move_up("D01") is True
    assert ll.to_stop_sequence() == ["A01", "D01", "B01", "C01", "A01"]
    assert ll.move_up("D01") is False  # 不能越过出发中心 head
    ll.remove_by_site_no("B01")
    assert ll.to_stop_sequence() == ["A01", "D01", "C01", "A01"]

    # 端到端接口测试：插单 -> 调序 -> 撤单
    base_plan = client.post(
        "/api/algo/plan",
        json={
            "center_no": "A01",
            "nodes": SAMPLE_NODES,
            "edges": SAMPLE_EDGES,
            "vehicles": [{"vehicle_id": "V1", "max_load": 100.0}],
            "algorithm": "GA",
        },
    ).json()
    route = base_plan["routes"][0]
    assert len(route["stop_chain"]) == len(route["stop_sequence"])
    assert route["stop_chain"][0]["prev_site_no"] is None
    assert route["stop_chain"][-1]["next_site_no"] is None

    # 撤单移除 E01
    removed_res = client.post(
        "/api/algo/route/adjust",
        json={
            "center_no": "A01",
            "nodes": SAMPLE_NODES,
            "edges": SAMPLE_EDGES,
            "vehicles": [{"vehicle_id": "V1", "max_load": 100.0}],
            "routes": [{"vehicle_id": "V1", "stop_sequence": route["stop_sequence"]}],
            "target_vehicle_id": "V1",
            "operation": "REMOVE",
            "site_no": "E01",
        },
    )
    assert removed_res.status_code == 200
    after_remove = removed_res.json()["routes"][0]
    assert "E01" not in after_remove["stop_sequence"]

    # 临时插单：把 E01 插回中心 A01 之后首位
    inserted_res = client.post(
        "/api/algo/route/adjust",
        json={
            "center_no": "A01",
            "nodes": SAMPLE_NODES,
            "edges": SAMPLE_EDGES,
            "vehicles": [{"vehicle_id": "V1", "max_load": 100.0}],
            "routes": [{"vehicle_id": "V1", "stop_sequence": after_remove["stop_sequence"]}],
            "target_vehicle_id": "V1",
            "operation": "INSERT_AFTER",
            "site_no": "E01",
            "anchor_site_no": "A01",
        },
    )
    assert inserted_res.status_code == 200
    after_insert = inserted_res.json()["routes"][0]
    assert after_insert["stop_sequence"][1] == "E01"
    assert after_insert["stop_chain"][1]["prev_site_no"] == "A01"


def test_unified_capacity_and_speed_without_vehicles_list():
    # 不传 vehicles 列表，仅传统一运力参数 max_capacity / vehicle_speed
    # 总重 20+30+25+15 = 90kg，设单车上限 50kg -> 自动切分为多趟且全部满足载重约束
    res = client.post(
        "/api/algo/plan",
        json={
            "center_no": "A01",
            "nodes": SAMPLE_NODES,
            "edges": SAMPLE_EDGES,
            "max_capacity": 50.0,
            "vehicle_speed": 0.4,
            "algorithm": "GA",
            "env_features": {"hour_of_day": 10, "weather": "SUNNY", "is_weekend": False},
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert len(body["routes"]) >= 2
    assert all(r["total_load"] <= 50.0 + 1e-6 for r in body["routes"])
    assert body["rule_report"]["feasible"] is True

    # 动态插单时同样只需传 max_capacity / vehicle_speed，超载后应触发 CAPACITY_LIMIT 违规
    first_route = body["routes"][0]
    other_site = next(
        n["site_no"]
        for n in SAMPLE_NODES
        if n["site_no"] != "A01" and n["site_no"] not in first_route["stop_sequence"]
    )
    adj_res = client.post(
        "/api/algo/route/adjust",
        json={
            "center_no": "A01",
            "nodes": SAMPLE_NODES,
            "edges": SAMPLE_EDGES,
            "max_capacity": 50.0,
            "vehicle_speed": 0.4,
            "routes": [
                {"vehicle_id": r["vehicle_id"], "stop_sequence": r["stop_sequence"]}
                for r in body["routes"]
            ],
            "target_vehicle_id": first_route["vehicle_id"],
            "operation": "INSERT_AFTER",
            "site_no": other_site,
            "anchor_site_no": "A01",
        },
    )
    assert adj_res.status_code == 200
    adj_body = adj_res.json()
    updated_first = adj_body["routes"][0]
    assert updated_first["stop_sequence"][1] == other_site
    if updated_first["total_load"] > 50.0:
        assert any(v["rule_name"] == "CAPACITY_LIMIT" for v in adj_body["rule_report"]["violations"])


DEMAND_EDGES = [
    {"from_no": "C", "to_no": "M1", "distance": 1.0},
    {"from_no": "M1", "to_no": "M2", "distance": 1.0},
    {"from_no": "M2", "to_no": "M3", "distance": 1.0},
    {"from_no": "M3", "to_no": "M4", "distance": 1.0},
    {"from_no": "M4", "to_no": "M5", "distance": 1.0},
    {"from_no": "C", "to_no": "M3", "distance": 10.0},
    {"from_no": "C", "to_no": "M5", "distance": 50.0},
]


def demand_nodes(demands):
    nodes = [{
        "site_no": "C", "site_name": "中心", "site_type": "CENTER",
        "demand": 0, "weight": 0, "service_min": 0,
    }]
    for index in range(1, 6):
        site_no = f"M{index}"
        active = demands.get(site_no, 0) > 0
        nodes.append({
            "site_no": site_no,
            "site_name": site_no,
            "site_type": "DELIVERY_POINT",
            "demand": demands.get(site_no, 0),
            # 零需求站点故意配置大重量和长服务时间，验证其不计入任务统计。
            "weight": 5 if active else 100,
            "service_min": 5 if active else 60,
            "priority": 3 if not active else 1,
            "latest_minute": 0 if not active else 1440,
        })
    return nodes


def demand_payload(demands, edges=None, algorithm="GREEDY"):
    return {
        "center_no": "C",
        "nodes": demand_nodes(demands),
        "edges": DEMAND_EDGES if edges is None else edges,
        "algorithm": algorithm,
        "enable_prediction": False,
        "max_capacity": 100,
    }


def planned_sites(body):
    return {
        site_no
        for route in body["routes"]
        for site_no in route["stop_sequence"]
        if site_no != "C"
    }


def test_demand_scenario_a_all_five_delivery_points():
    res = client.post("/api/algo/plan", json=demand_payload({f"M{i}": 1 for i in range(1, 6)}))
    assert res.status_code == 200
    assert planned_sites(res.json()) == {"M1", "M2", "M3", "M4", "M5"}


def test_demand_scenario_b_only_m3_m5_for_all_algorithms():
    demands = {"M3": 2, "M5": 1}
    for algorithm in ("GREEDY", "GA", "SA"):
        res = client.post("/api/algo/plan", json=demand_payload(demands, algorithm=algorithm))
        assert res.status_code == 200, res.text
        body = res.json()
        assert planned_sites(body) == {"M3", "M5"}
        assert sum(route["total_load"] for route in body["routes"]) == 10
        full_path = {site for route in body["routes"] for site in route["full_path"]}
        assert full_path & {"M1", "M2", "M4"}  # 零需求节点仍可作为最短路途经点
        for route in body["routes"]:
            assert "M1" not in route["arrival_times"]
            assert "M2" not in route["arrival_times"]
            assert "M4" not in route["arrival_times"]


def test_demand_scenario_c_no_delivery_task():
    res = client.post("/api/algo/plan", json=demand_payload({}))
    assert res.status_code == 400
    assert res.json()["detail"] == "当前没有需要配送的站点"


def test_demand_scenario_d_isolated_zero_demand_nodes_do_not_block():
    isolated_zero_nodes = {"M1", "M2", "M4"}
    edges = [
        edge for edge in DEMAND_EDGES
        if edge["from_no"] not in isolated_zero_nodes and edge["to_no"] not in isolated_zero_nodes
    ]
    res = client.post("/api/algo/plan", json=demand_payload({"M3": 1, "M5": 1}, edges=edges))
    assert res.status_code == 200, res.text
    body = res.json()
    assert planned_sites(body) == {"M3", "M5"}
    assert body["graph_summary"]["connected"] is False
    assert set(body["graph_summary"]["unreachable_sites"]) == isolated_zero_nodes


def test_demand_scenario_e_isolated_active_site_is_rejected():
    edges = [edge for edge in DEMAND_EDGES if "M3" not in (edge["from_no"], edge["to_no"])]
    res = client.post("/api/algo/plan", json=demand_payload({"M3": 1, "M5": 1}, edges=edges))
    assert res.status_code == 400
    assert "M3" in res.json()["detail"]
    assert "不可达" in res.json()["detail"]


def test_route_adjust_excludes_and_rejects_zero_demand_stops():
    demands = {"M3": 1, "M5": 1}
    base_res = client.post("/api/algo/plan", json=demand_payload(demands))
    route = base_res.json()["routes"][0]
    payload = {
        **demand_payload(demands),
        "routes": [{
            "vehicle_id": route["vehicle_id"],
            # 模拟旧结果中误留的零需求 M1，调整时应自动剔除。
            "stop_sequence": ["C", "M1", *route["stop_sequence"][1:]],
        }],
        "target_vehicle_id": route["vehicle_id"],
        "operation": "MOVE_UP",
        "site_no": route["stop_sequence"][-2],
    }
    adjusted = client.post("/api/algo/route/adjust", json=payload)
    assert adjusted.status_code == 200, adjusted.text
    assert "M1" not in adjusted.json()["routes"][0]["stop_sequence"]

    payload.update({"operation": "INSERT_AFTER", "site_no": "M1", "anchor_site_no": "C"})
    rejected = client.post("/api/algo/route/adjust", json=payload)
    assert rejected.status_code == 400
    assert "零需求站点" in rejected.json()["detail"]
