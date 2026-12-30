"""Read-only algorithm experiments. One shared distance matrix per planning request."""

from time import perf_counter
from typing import Literal

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field

from app.classroom import make_classroom, make_small
from app.optimize.solvers import decode_and_evaluate
from app.pipeline.planner import prepare_plan, solve_prepared
from app.schemas import PlanRequest
from app.search.pathfinder import PathFinder

router = APIRouter()


class Experiment(BaseModel):
    plan: PlanRequest | None = None
    start: str | None = None
    end: str | None = None
    generations: int = Field(30, ge=10, le=80)
    iterations: int = Field(100, ge=20, le=500)


class PopulationTrace:
    """Store each permutation once. Generations carry sorted indices and costs."""

    def __init__(self):
        self.ids = {}
        self.frames = []

    def index(self, order):
        return self.ids.setdefault(tuple(order), len(self.ids))

    def generation(self, scored, count, best, cost):
        self.frames.append(
            {
                "population": [(self.index(ind), c) for c, ind in scored],
                "elite": count,
                "best": best,
                "bestCost": cost,
                "children": [],
            }
        )

    def child(self, first, second, a, b, child, swap):
        self.frames[-1]["children"].append(
            {
                "first": self.index(first),
                "second": self.index(second),
                "a": a,
                "b": b,
                "child": self.index(child),
                "swap": swap,
            }
        )


def experiment(mode, body):
    plan = body.plan.model_copy() if body.plan is not None else None
    if plan is None:
        case = make_classroom() if mode == "dijkstra" else make_small()
        plan = PlanRequest(
            center_no=case.center_no,
            nodes=case.nodes,
            edges=case.edges,
            max_capacity=case.default_capacity,
            vehicle_speed=case.default_speed,
            enable_prediction=False,
        )
    ids = [n.site_no for n in plan.nodes]
    if not 2 <= len(ids) <= 40 or len(plan.edges) > 160:
        raise ValueError("演示支持 2 至 40 个站点、最多 160 条道路")
    if len(set(ids)) != len(ids) or plan.center_no not in ids:
        raise ValueError("请检查站点编号与配送中心")
    result = {"nodes": plan.nodes, "edges": plan.edges, "rows": [], "frames": []}
    if mode == "dijkstra":
        start, end = body.start or plan.center_no, body.end or ids[-1]
        if start not in ids or end not in ids or start == end:
            raise ValueError("请选择不同的有效起终点")
        found, path, distance, _, _ = PathFinder(plan.nodes, plan.edges).shortest_path(
            start, end, trace=result["frames"]
        )
        result.update(path=path, distance=distance if found else None)
        if not found:
            result["frames"].append(
                dict(
                    result["frames"][-1], event="队列已空，终点不可达", queue=[], v=None
                )
            )
        return result

    plan.ga_generations, plan.sa_iterations = body.generations, body.iterations
    prepared = prepare_plan(plan)
    _, capacity, args = prepared
    if mode != "compare" and len(args[0]) < 2:
        raise ValueError("交叉或交换至少需要两个有需求的配送站")
    paths = []
    lookup = {}

    def evaluate(order):
        return decode_and_evaluate(order, *args[1:], max_capacity=capacity)

    def route_index(order):
        # Keep only expanded site numbers, never cache the full stop chains.
        key = tuple(order)
        if key not in lookup:
            lookup[key] = len(paths)
            paths.append([r.full_path for r in evaluate(key)[3]])
        return lookup[key]

    for algorithm in ["GREEDY", "GA", "SA"] if mode == "compare" else [mode.upper()]:
        plan.algorithm = algorithm
        trace = PopulationTrace() if mode == "ga" else [] if mode == "sa" else None
        begin = perf_counter()
        order, history = solve_prepared(plan, prepared, trace)
        elapsed = (perf_counter() - begin) * 1000
        cost, distance, minutes, routes = evaluate(order)
        result["rows"].append(
            {
                "algorithm": algorithm,
                "distance": distance,
                "minutes": minutes,
                "penalty": round(cost - distance - 0.2 * minutes, 8),
                "cost": cost,
                "ms": elapsed,
                "history": history,
                "paths": [r.full_path for r in routes],
            }
        )
        if trace is not None:
            if mode == "ga":
                result["genes"] = list(trace.ids)
                trace = trace.frames
            lookup[tuple(order)] = 0
            paths.append(result["rows"][0]["paths"])
            for frame in trace:
                frame["route"] = route_index(frame["best"])
                if mode == "sa":
                    current = (
                        frame["candidate"] if frame["accepted"] else frame["current"]
                    )
                    frame["currentRoute"] = route_index(current)
            result.update(frames=trace, paths=paths)
    return result


@router.post("/api/algo/demo/{mode}")
def analyze(mode: Literal["dijkstra", "ga", "sa", "compare"], body: Experiment):
    try:
        return experiment(mode, body)
    except ValueError as error:
        raise HTTPException(400, str(error)) from error
