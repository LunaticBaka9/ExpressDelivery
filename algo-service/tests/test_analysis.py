from fastapi.testclient import TestClient

from app.analysis import Experiment, experiment
from app.classroom import make_classroom, make_small
from app.main import app
from app.pipeline.planner import run_delivery_plan
from app.schemas import PlanRequest
from app.search.pathfinder import PathFinder


def test_relaxation_and_path():
    case = make_classroom()
    finder = PathFinder(case.nodes, case.edges)
    frames = []
    regular = finder.shortest_path("A", "D")
    assert regular == finder.shortest_path("A", "D", trace=frames)
    assert regular[1:3] == (list("ABCD"), 5)
    assert frames[-1]["path"] == regular[1]
    assert any(f.get("old") == 6 and f["candidate"] == 3 for f in frames)


def test_trace_equivalence_and_budget():
    case = make_small()
    req = PlanRequest(
        center_no="A",
        nodes=case.nodes,
        edges=case.edges,
        max_capacity=70,
        enable_prediction=False,
        ga_generations=30,
        sa_iterations=100,
    )
    comparison = experiment("compare", Experiment())
    assert not comparison["frames"]
    for row in comparison["rows"]:
        req.algorithm = row["algorithm"]
        regular = run_delivery_plan(req)
        assert row["history"] == regular.convergence_history
        assert row["paths"] == [r.full_path for r in regular.routes]
        if req.algorithm == "GREEDY":
            continue
        replay = experiment(req.algorithm.lower(), Experiment())
        assert [round(f["bestCost"], 2) for f in replay["frames"]] == row["history"]
        assert replay["rows"][0]["paths"] == row["paths"]
        if req.algorithm == "SA":
            for f in replay["frames"]:
                assert (f["draw"] is None) == (f["delta"] < 0)
                assert f["accepted"] == (
                    f["draw"] is None or f["draw"] < f["probability"]
                )
    client = TestClient(app)
    assert client.post("/api/algo/demo/ga", json={"generations": 81}).status_code == 422
    assert client.post("/api/algo/demo/sa", json={}).status_code == 200
