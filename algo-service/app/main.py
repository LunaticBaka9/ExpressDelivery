"""
algo-service 微服务入口模块（FastAPI）

整体定位：
    本服务是“无状态纯计算”的独立 Python AI 算法微服务，不直接连接 MySQL。
    上游 Spring Boot 后端负责从数据库读取业务实体并组装成 JSON（节点、路段、车辆、环境特征），
    通过 HTTP POST 发送到本服务，本服务完成五大 AI 模块计算后返回结构化规划结果。

对外暴露的端点：
    1. GET  /health                  -> 服务存活探针
    2. POST /api/algo/connectivity   -> 无向图路网连通性与通车状态检查（BFS/DFS）
    3. POST /api/algo/search         -> 单次最短路径搜索（支持 Dijkstra / A*）
    4. POST /api/algo/plan           -> 综合配送规划（串联 预测 -> 搜索 -> 优化 -> 规则推理）
    5. POST /api/algo/route/adjust -> 路线调整
    6. POST /api/algo/demo/{mode} -> 只读算法分析
"""

from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from app.pipeline.planner import adjust_delivery_route, run_delivery_plan
from app.schemas import (
    ConnectivityRequest,
    ConnectivityResponse,
    PlanRequest,
    PlanResponse,
    RouteAdjustRequest,
    SearchRequest,
    SearchResponse,
)
from app.search.pathfinder import PathFinder
from app.analysis import router as analysis_router

app = FastAPI(
    title="ExpressDelivery Algorithm Service",
    description="小规模快递配送路径规划系统 - 独立 Python AI 算法微服务（纯双向无向图模型）",
    version="1.1.0",
)

# 允许前端调试或 Spring Boot 网关跨域访问
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health")
def health_check():
    """健康检查接口，用于确认算法微服务已正常启动。"""
    return {"status": "ok", "service": "algo-service"}


app.include_router(analysis_router)

@app.post("/api/algo/connectivity", response_model=ConnectivityResponse)
def check_connectivity(req: ConnectivityRequest):
    """
    路网通车与连通性诊断入口：
    基于纯双向无向邻接矩阵执行 BFS / DFS 遍历，检测全图连通性、孤立节点与封路影响。
    """
    pf = PathFinder(req.nodes, req.edges)
    summary = pf.summarize_graph(start_no=req.center_no, traversal=req.traversal)
    return ConnectivityResponse(
        connected=summary.connected,
        traversal=req.traversal,
        vertex_count=summary.vertex_count,
        open_edge_count=summary.open_edge_count,
        closed_edge_count=summary.closed_edge_count,
        matrix_symmetric=summary.matrix_symmetric,
        unreachable_sites=summary.unreachable_sites,
        isolated_sites=pf.find_isolated_sites(),
    )


@app.post("/api/algo/search", response_model=SearchResponse)
def search_shortest_path(req: SearchRequest):
    """
    任务 1 独立入口：两点间最短路径搜索。
    根据前端/后端传入的节点与无向道路快照构建对称邻接矩阵，再执行 Dijkstra 或 A* 算法。
    """
    pf = PathFinder(req.nodes, req.edges)
    reachable, path, dist, time_min, segments = pf.shortest_path(
        req.start_no, req.end_no, req.algorithm
    )
    summary = pf.summarize_graph(start_no=req.start_no)
    transit_nodes = path[1:-1] if reachable and len(path) > 2 else []
    return SearchResponse(
        reachable=reachable,
        algorithm=req.algorithm,
        path=path,
        transit_nodes=transit_nodes,
        hop_count=max(0, len(path) - 1) if reachable else 0,
        total_distance=round(dist, 3) if reachable else -1.0,
        total_time_min=round(time_min, 2) if reachable else -1.0,
        edge_segments=segments,
        graph_summary=summary,
    )


@app.post("/api/algo/plan", response_model=PlanResponse)
def plan_delivery(req: PlanRequest):
    """
    任务 5 综合规划入口：
    调用 pipeline.planner.run_delivery_plan 完成“预测 -> 无向图最短路搜索 -> GA/SA 优化 -> 规则校验”全流程。
    """
    try:
        return run_delivery_plan(req)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc


@app.post("/api/algo/route/adjust", response_model=PlanResponse)
def adjust_route(req: RouteAdjustRequest):
    """
    基于双向链表的单车停靠序列局部动态调整入口（临时插单、撤单、上下调序、互换），
    完成链表指针修改后自动重算相邻路段里程、到达时间、展开全路径与规则校验结果。
    """
    try:
        return adjust_delivery_route(req)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
