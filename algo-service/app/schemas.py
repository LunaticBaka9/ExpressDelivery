from typing import Any, Dict, List, Literal, Optional
from pydantic import BaseModel, Field


class NodeDTO(BaseModel):
    site_no: str = Field(..., description="站点唯一编号，如 A01")
    site_name: str = Field(..., description="站点名称")
    site_type: str = Field(default="DELIVERY_POINT", description="CENTER / HUB / DELIVERY_POINT")
    coord_x: float = Field(default=0.0, description="模拟路网 X 坐标")
    coord_y: float = Field(default=0.0, description="模拟路网 Y 坐标")
    # 以下字段为后续升级真实地图预留扩展位
    longitude: Optional[float] = Field(default=None, description="真实地图经度（预留扩展）")
    latitude: Optional[float] = Field(default=None, description="真实地图纬度（预留扩展）")
    coord_type: Literal["SIMULATED", "WGS84", "GCJ02"] = Field(
        default="SIMULATED", description="坐标系类型（SIMULATED/WGS84/GCJ02）"
    )
    demand: int = Field(default=1, ge=0, description="非负整数配送需求件数；缺省按 1 兼容旧请求，0 表示无配送任务")
    weight: float = Field(default=0.0, ge=0.0, description="货物总重量（kg）")
    priority: int = Field(default=1, ge=1, le=3, description="优先级 1-普通 2-优先 3-加急")
    earliest_minute: int = Field(default=0, ge=0, description="最早允许到达时间（分钟）")
    latest_minute: int = Field(default=1440, ge=0, description="最晚允许到达时间（分钟）")
    service_min: float = Field(default=10.0, ge=0.0, description="默认卸货/服务耗时（分钟）")
    extra: Optional[Dict[str, Any]] = Field(default=None, description="扩展属性预留位")


class EdgeDTO(BaseModel):
    from_no: str = Field(..., description="端点 A 站点编号")
    to_no: str = Field(..., description="端点 B 站点编号")
    distance: float = Field(..., gt=0, description="路段距离（km）")
    base_time_min: Optional[float] = Field(default=None, gt=0, description="基准通行时间（分钟）")
    status: int = Field(default=1, ge=0, le=1, description="道路通车状态：1-通车，0-封路/不可通行")
    # 本系统严格采用纯双向无向图，保留 bidirectional 字段仅用于向后兼容旧调用方
    bidirectional: bool = Field(default=True, description="兼容字段，图建模一律按双向无向边对称处理")
    # 以下字段为后续升级真实道路建模预留扩展位
    road_level: str = Field(default="NORMAL", description="道路等级（HIGHWAY/ARTERIAL/SECONDARY/LOCAL/NORMAL）")
    traffic_factor: float = Field(default=1.0, gt=0, description="路段局部拥堵系数（预留扩展）")
    geometry: Optional[List[List[float]]] = Field(default=None, description="真实道路几何折线点串 [[x, y], ...]（预留扩展）")


class VehicleDTO(BaseModel):
    vehicle_id: str = Field(..., description="车辆编号")
    max_load: float = Field(default=100.0, gt=0, description="最大载重（kg）")
    speed_km_per_min: float = Field(default=0.5, gt=0, description="平均行驶速度（km/min，0.5约30km/h）")


class EnvFeaturesDTO(BaseModel):
    hour_of_day: int = Field(default=10, ge=0, le=23, description="当前时段 0-23")
    weather: Literal["SUNNY", "RAINY", "SNOWY", "FOGGY"] = Field(default="SUNNY", description="天气状况")
    is_weekend: bool = Field(default=False, description="是否周末")


class GraphSummaryDTO(BaseModel):
    vertex_count: int
    open_edge_count: int
    closed_edge_count: int
    connected: bool
    matrix_symmetric: bool = True
    unreachable_sites: List[str] = Field(default_factory=list)


class PathSegmentDTO(BaseModel):
    from_no: str
    to_no: str
    distance: float
    time_min: float
    road_level: str = "NORMAL"
    geometry: Optional[List[List[float]]] = None


class SearchRequest(BaseModel):
    nodes: List[NodeDTO]
    edges: List[EdgeDTO]
    start_no: str
    end_no: str
    algorithm: Literal["dijkstra", "astar"] = Field(default="dijkstra")


class SearchResponse(BaseModel):
    reachable: bool
    algorithm: str
    path: List[str]
    transit_nodes: List[str] = Field(default_factory=list)
    hop_count: int = 0
    total_distance: float
    total_time_min: float
    edge_segments: List[PathSegmentDTO] = Field(default_factory=list)
    graph_summary: Optional[GraphSummaryDTO] = None


class ConnectivityRequest(BaseModel):
    nodes: List[NodeDTO]
    edges: List[EdgeDTO]
    center_no: Optional[str] = None
    traversal: Literal["bfs", "dfs"] = Field(default="bfs")


class ConnectivityResponse(BaseModel):
    connected: bool
    traversal: str
    vertex_count: int
    open_edge_count: int
    closed_edge_count: int
    matrix_symmetric: bool
    unreachable_sites: List[str] = Field(default_factory=list)
    isolated_sites: List[str] = Field(default_factory=list)


class PlanRequest(BaseModel):
    center_no: str = Field(..., description="配送中心站点编号")
    nodes: List[NodeDTO]
    edges: List[EdgeDTO]
    max_capacity: Optional[float] = Field(default=None, gt=0, description="单车默认最大载重（kg）")
    vehicle_speed: Optional[float] = Field(default=None, gt=0, description="平均行驶速度（km/min，默认 0.5 约 30km/h）")
    # 向下兼容旧版多车列表；未提供时统一按 max_capacity / vehicle_speed 自动按载重切分
    vehicles: Optional[List[VehicleDTO]] = Field(default=None)
    algorithm: Literal["GA", "SA", "GREEDY"] = Field(default="GA")
    env_features: EnvFeaturesDTO = Field(default_factory=EnvFeaturesDTO)
    enable_prediction: bool = Field(default=True, description="是否启用动态路况评估修正通行耗时")
    ga_generations: int = Field(default=60, ge=10, le=500)
    sa_iterations: int = Field(default=200, ge=20, le=2000)


class RouteStopNodeDTO(BaseModel):
    order_index: int
    site_no: str
    site_name: str
    site_type: str = "DELIVERY_POINT"
    prev_site_no: Optional[str] = None
    next_site_no: Optional[str] = None
    weight: float = 0.0
    priority: int = 1
    leg_distance: float = 0.0
    leg_time_min: float = 0.0
    cumulative_distance: float = 0.0
    cumulative_load: float = 0.0
    arrival_time_min: float = 0.0
    departure_time_min: float = 0.0
    leg_path: List[str] = Field(default_factory=list)


class VehicleRouteResult(BaseModel):
    vehicle_id: str
    stop_sequence: List[str]
    stop_chain: List[RouteStopNodeDTO] = Field(default_factory=list)
    full_path: List[str]
    total_load: float
    total_distance: float
    total_time_min: float
    arrival_times: Dict[str, float]


class RouteSnapshotDTO(BaseModel):
    vehicle_id: str
    stop_sequence: List[str]


class RouteAdjustRequest(BaseModel):
    center_no: str = Field(..., description="配送中心站点编号")
    nodes: List[NodeDTO]
    edges: List[EdgeDTO]
    max_capacity: Optional[float] = Field(default=None, gt=0, description="单车默认最大载重（kg）")
    vehicle_speed: Optional[float] = Field(default=None, gt=0, description="平均行驶速度（km/min）")
    vehicles: Optional[List[VehicleDTO]] = Field(default=None)
    routes: List[RouteSnapshotDTO] = Field(..., description="当前各车辆停靠序列快照")
    target_vehicle_id: str = Field(..., description="要调整的目标车辆编号")
    operation: Literal["INSERT_AFTER", "INSERT_BEFORE", "REMOVE", "MOVE_UP", "MOVE_DOWN", "SWAP"]
    site_no: str = Field(..., description="被操作站点编号（插单/撤单/移动/互换站点A）")
    anchor_site_no: Optional[str] = Field(default=None, description="参考站点编号（插单锚点或互换站点B）")
    env_features: EnvFeaturesDTO = Field(default_factory=EnvFeaturesDTO)
    enable_prediction: bool = Field(default=True)
    algorithm: str = Field(default="GA")


class RuleViolation(BaseModel):
    rule_name: str
    severity: Literal["HARD", "SOFT"]
    vehicle_id: Optional[str] = None
    site_no: Optional[str] = None
    message: str
    penalty: float


class RuleValidationReport(BaseModel):
    feasible: bool
    total_penalty: float
    violations: List[RuleViolation]
    summary: str


class PlanResponse(BaseModel):
    algorithm: str
    total_distance: float
    total_time_min: float
    routes: List[VehicleRouteResult]
    convergence_history: List[float]
    predicted_traffic_factor: float
    rule_report: RuleValidationReport
    graph_summary: Optional[GraphSummaryDTO] = None
