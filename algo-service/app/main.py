from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from app.pipeline.planner import run_delivery_plan
from app.schemas import PlanRequest, PlanResponse, SearchRequest, SearchResponse
from app.search.pathfinder import PathFinder

app = FastAPI(
    title="ExpressDelivery Algorithm Service",
    description="小规模快递配送路径规划系统 - 独立 Python AI 算法微服务",
    version="1.0.0",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health")
def health_check():
    return {"status": "ok", "service": "algo-service"}


@app.post("/api/algo/search", response_model=SearchResponse)
def search_shortest_path(req: SearchRequest):
    pf = PathFinder(req.nodes, req.edges)
    reachable, path, dist, time_min = pf.shortest_path(req.start_no, req.end_no, req.algorithm)
    return SearchResponse(
        reachable=reachable,
        algorithm=req.algorithm,
        path=path,
        total_distance=round(dist, 3) if reachable else -1.0,
        total_time_min=round(time_min, 2) if reachable else -1.0,
    )


@app.post("/api/algo/plan", response_model=PlanResponse)
def plan_delivery(req: PlanRequest):
    return run_delivery_plan(req)
