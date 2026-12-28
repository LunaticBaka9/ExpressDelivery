"""
任务 1：搜索与规划模块（search/pathfinder.py）

模块职责（纯双向无向图邻接矩阵模型）：
    1. 将配送中心与配送点统一纳入图顶点索引 0 .. V-1；
    2. 按纯双向无向图规则构建对称邻接矩阵（matrix[u][v] == matrix[v][u]）：
       - 道路通车（status == 1）时对称写入距离与通行耗时；
       - 封路（status == 0）或无连线节点对视为不可达（INF）；
    3. 结合机器学习预测的全局拥堵系数与路段局部拥堵系数，动态计算实际通行耗时；
    4. 提供 BFS / DFS 全图连通性检查与不可达站点诊断；
    5. 基于无向邻接矩阵实现 Dijkstra 与 A* 最短路径搜索，返回完整节点序列（含中转节点）与分段明细；
    6. 预计算全源最短距离/耗时/路径矩阵，供 GA/SA 优化调度高频查表。
"""

import heapq
import math
from collections import deque
from typing import Dict, List, Optional, Tuple
from app.schemas import EdgeDTO, GraphSummaryDTO, NodeDTO, PathSegmentDTO

INF = float("inf")
UNREACHABLE_MATRIX_COST = 1e9

class PathFinder:
    """基于纯双向无向图邻接矩阵的路网建模与最短路径搜索器"""

    def __init__(
        self,
        nodes: List[NodeDTO],
        edges: List[EdgeDTO],
        traffic_factor: float = 1.0,
        default_speed_km_per_min: float = 0.5,
    ):
        self.nodes: Dict[str, NodeDTO] = {}
        self.idx_to_site: List[str] = []
        self.site_to_idx: Dict[str, int] = {}

        for node in nodes:
            if node.site_no in self.site_to_idx:
                continue
            idx = len(self.idx_to_site)
            self.nodes[node.site_no] = node
            self.idx_to_site.append(node.site_no)
            self.site_to_idx[node.site_no] = idx

        self.vex_num = len(self.idx_to_site)
        self.traffic_factor = traffic_factor

        # 邻接矩阵对称初始化：对角线为 0，其余为 INF
        self.dist_matrix_adj: List[List[float]] = [
            [0.0 if i == j else INF for j in range(self.vex_num)]
            for i in range(self.vex_num)
        ]
        self.time_matrix_adj: List[List[float]] = [
            [0.0 if i == j else INF for j in range(self.vex_num)]
            for i in range(self.vex_num)
        ]
        self.edge_meta_adj: List[List[Optional[EdgeDTO]]] = [
            [None for _ in range(self.vex_num)] for _ in range(self.vex_num)
        ]

        # 按无向图规范化边对，避免同一无向边重复计数；若后写入封路状态，则同步置为 INF
        undirected_state: Dict[Tuple[int, int], EdgeDTO] = {}
        for edge in edges:
            u = self.site_to_idx.get(edge.from_no)
            v = self.site_to_idx.get(edge.to_no)
            if u is None or v is None or u == v:
                continue
            key = (min(u, v), max(u, v))
            undirected_state[key] = edge

        self.open_edge_count = 0
        self.closed_edge_count = 0

        for (u, v), edge in undirected_state.items():
            if edge.status != 1:
                self.closed_edge_count += 1
                self.dist_matrix_adj[u][v] = INF
                self.dist_matrix_adj[v][u] = INF
                self.time_matrix_adj[u][v] = INF
                self.time_matrix_adj[v][u] = INF
                self.edge_meta_adj[u][v] = None
                self.edge_meta_adj[v][u] = None
                continue

            speed = default_speed_km_per_min if default_speed_km_per_min > 0 else 0.5
            base_time = edge.base_time_min if edge.base_time_min is not None else edge.distance / speed
            actual_time = base_time * traffic_factor * edge.traffic_factor

            # 严格对称写入无向图邻接矩阵
            self.dist_matrix_adj[u][v] = edge.distance
            self.dist_matrix_adj[v][u] = edge.distance
            self.time_matrix_adj[u][v] = actual_time
            self.time_matrix_adj[v][u] = actual_time
            self.edge_meta_adj[u][v] = edge
            self.edge_meta_adj[v][u] = edge
            self.open_edge_count += 1

    def is_matrix_symmetric(self) -> bool:
        """校验邻接矩阵是否严格满足无向图对称性 matrix[u][v] == matrix[v][u]。"""
        for i in range(self.vex_num):
            for j in range(i + 1, self.vex_num):
                if self.dist_matrix_adj[i][j] != self.dist_matrix_adj[j][i]:
                    return False
                if self.time_matrix_adj[i][j] != self.time_matrix_adj[j][i]:
                    return False
        return True

    def _heuristic(self, u_idx: int, v_idx: int) -> float:
        """
        A* 可采纳启发式函数 h(u, v)：
        - 真实地图坐标（WGS84/GCJ02 且含经纬度）时使用 Haversine 球面大圆下界距离；
        - 模拟平面坐标时使用欧氏直线距离作为下界估计。
        """
        nu = self.nodes[self.idx_to_site[u_idx]]
        nv = self.nodes[self.idx_to_site[v_idx]]
        if (
            nu.coord_type != "SIMULATED"
            and nv.coord_type != "SIMULATED"
            and nu.longitude is not None
            and nu.latitude is not None
            and nv.longitude is not None
            and nv.latitude is not None
        ):
            return self._haversine_km(nu.latitude, nu.longitude, nv.latitude, nv.longitude)
        return math.hypot(nu.coord_x - nv.coord_x, nu.coord_y - nv.coord_y)

    @staticmethod
    def _haversine_km(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
        r = 6371.0
        phi1, phi2 = math.radians(lat1), math.radians(lat2)
        dphi = math.radians(lat2 - lat1)
        dlambda = math.radians(lon2 - lon1)
        a = math.sin(dphi / 2) ** 2 + math.cos(phi1) * math.cos(phi2) * math.sin(dlambda / 2) ** 2
        return 2 * r * math.atan2(math.sqrt(a), math.sqrt(1 - a))

    def reachable_from_bfs(self, start_no: str) -> List[str]:
        """BFS 遍历从指定顶点出发所有可达的站点编号。"""
        start_idx = self.site_to_idx.get(start_no)
        if start_idx is None:
            return []
        visited = [False] * self.vex_num
        queue = deque([start_idx])
        visited[start_idx] = True
        order: List[str] = []
        while queue:
            u = queue.popleft()
            order.append(self.idx_to_site[u])
            row = self.dist_matrix_adj[u]
            for v in range(self.vex_num):
                if v != u and row[v] < INF and not visited[v]:
                    visited[v] = True
                    queue.append(v)
        return order

    def reachable_from_dfs(self, start_no: str) -> List[str]:
        """DFS 遍历从指定顶点出发所有可达的站点编号。"""
        start_idx = self.site_to_idx.get(start_no)
        if start_idx is None:
            return []
        visited = [False] * self.vex_num
        stack = [start_idx]
        order: List[str] = []
        while stack:
            u = stack.pop()
            if visited[u]:
                continue
            visited[u] = True
            order.append(self.idx_to_site[u])
            row = self.dist_matrix_adj[u]
            for v in range(self.vex_num - 1, -1, -1):
                if v != u and row[v] < INF and not visited[v]:
                    stack.append(v)
        return order

    def is_connected(self, traversal: str = "bfs") -> bool:
        """检查无向图在当前通车状态下是否全图连通。"""
        if self.vex_num == 0:
            return False
        if self.vex_num == 1:
            return True
        start_no = self.idx_to_site[0]
        reached = (
            self.reachable_from_dfs(start_no)
            if traversal == "dfs"
            else self.reachable_from_bfs(start_no)
        )
        return len(reached) == self.vex_num

    def find_unreachable_sites(self, start_no: Optional[str] = None, traversal: str = "bfs") -> List[str]:
        if self.vex_num == 0:
            return []
        anchor = start_no if start_no in self.site_to_idx else self.idx_to_site[0]
        reached = set(
            self.reachable_from_dfs(anchor)
            if traversal == "dfs"
            else self.reachable_from_bfs(anchor)
        )
        return [site_no for site_no in self.idx_to_site if site_no not in reached]

    def find_isolated_sites(self) -> List[str]:
        isolated: List[str] = []
        for u in range(self.vex_num):
            has_open_edge = any(
                v != u and self.dist_matrix_adj[u][v] < INF for v in range(self.vex_num)
            )
            if not has_open_edge:
                isolated.append(self.idx_to_site[u])
        return isolated

    def summarize_graph(
        self, start_no: Optional[str] = None, traversal: str = "bfs"
    ) -> GraphSummaryDTO:
        return GraphSummaryDTO(
            vertex_count=self.vex_num,
            open_edge_count=self.open_edge_count,
            closed_edge_count=self.closed_edge_count,
            connected=self.is_connected(traversal=traversal),
            matrix_symmetric=self.is_matrix_symmetric(),
            unreachable_sites=self.find_unreachable_sites(start_no=start_no, traversal=traversal),
        )

    def shortest_path(
        self, start_no: str, end_no: str, algorithm: str = "dijkstra", *, trace=None
    ) -> Tuple[bool, List[str], float, float, List[PathSegmentDTO]]:
        """
        严格基于无向对称邻接矩阵执行 Dijkstra / A* 最短路径搜索。
        返回值：(是否可达, 完整节点编号序列(含中转节点), 最短总距离, 实际总耗时, 分段道路明细)
        """
        start_idx = self.site_to_idx.get(start_no)
        end_idx = self.site_to_idx.get(end_no)
        if start_idx is None or end_idx is None:
            return False, [], INF, INF, []
        if start_idx == end_idx:
            return True, [start_no], 0.0, 0.0, []

        dist = [INF] * self.vex_num
        time_arr = [INF] * self.vex_num
        parent = [-1] * self.vex_num
        visited = [False] * self.vex_num

        dist[start_idx] = 0.0
        time_arr[start_idx] = 0.0
        pq: List[Tuple[float, int]] = [(0.0, start_idx)]

        def snapshot(event, u, **detail):
            trace.append(dict(event=event, u=u, queue=sorted(pq),
                              dist=[None if x == INF else x for x in dist],
                              parent=parent.copy(), visited=visited.copy(), **detail))

        if trace is not None:
            snapshot("初始化", start_idx)
        while pq:
            _, u = heapq.heappop(pq)
            if visited[u]:
                if trace is not None:
                    snapshot("跳过过期队项", u)
                continue
            visited[u] = True
            if trace is not None:
                snapshot("确定最短距离", u)
            if u == end_idx:
                break

            row_dist = self.dist_matrix_adj[u]
            row_time = self.time_matrix_adj[u]
            for v in range(self.vex_num):
                w_dist = row_dist[v]
                if v == u or visited[v] or w_dist >= INF:
                    continue
                new_dist = dist[u] + w_dist
                old = dist[v]
                if new_dist < old:
                    dist[v] = new_dist
                    time_arr[v] = time_arr[u] + row_time[v]
                    parent[v] = u
                    f_score = new_dist + (self._heuristic(v, end_idx) if algorithm == "astar" else 0.0)
                    heapq.heappush(pq, (f_score, v))
                if trace is not None:
                    snapshot("更新距离和前驱" if new_dist < old else "保留原距离", u,
                             v=v, old=None if old == INF else old, weight=w_dist, candidate=new_dist)

        if dist[end_idx] >= INF:
            return False, [], INF, INF, []

        idx_path: List[int] = []
        cur = end_idx
        while cur != -1:
            idx_path.append(cur)
            if trace is not None:
                snapshot("回溯路径", cur, path=[self.idx_to_site[i] for i in reversed(idx_path)])
            cur = parent[cur]
        idx_path.reverse()

        site_path = [self.idx_to_site[i] for i in idx_path]
        segments: List[PathSegmentDTO] = []
        for u_idx, v_idx in zip(idx_path[:-1], idx_path[1:]):
            meta = self.edge_meta_adj[u_idx][v_idx]
            segments.append(
                PathSegmentDTO(
                    from_no=self.idx_to_site[u_idx],
                    to_no=self.idx_to_site[v_idx],
                    distance=round(self.dist_matrix_adj[u_idx][v_idx], 3),
                    time_min=round(self.time_matrix_adj[u_idx][v_idx], 2),
                    road_level=meta.road_level if meta else "NORMAL",
                    geometry=meta.geometry if meta else None,
                )
            )

        return True, site_path, dist[end_idx], time_arr[end_idx], segments

    def build_all_pairs_matrix(
        self, target_nos: List[str]
    ) -> Tuple[Dict[Tuple[str, str], float], Dict[Tuple[str, str], float], Dict[Tuple[str, str], List[str]]]:
        """
        基于无向图邻接矩阵预计算目标站点之间的全源最短路径/耗时/中转展开矩阵，
        利用对称性仅计算上三角并对称填充下三角，供 GA/SA 高频评估调用。
        """
        dist_matrix: Dict[Tuple[str, str], float] = {}
        time_matrix: Dict[Tuple[str, str], float] = {}
        path_matrix: Dict[Tuple[str, str], List[str]] = {}

        for i, u in enumerate(target_nos):
            dist_matrix[(u, u)] = 0.0
            time_matrix[(u, u)] = 0.0
            path_matrix[(u, u)] = [u]
            for v in target_nos[i + 1 :]:
                reachable, path, d, t, _ = self.shortest_path(u, v, algorithm="dijkstra")
                if reachable:
                    dist_matrix[(u, v)] = d
                    dist_matrix[(v, u)] = d
                    time_matrix[(u, v)] = t
                    time_matrix[(v, u)] = t
                    path_matrix[(u, v)] = path
                    path_matrix[(v, u)] = list(reversed(path))
                else:
                    dist_matrix[(u, v)] = UNREACHABLE_MATRIX_COST
                    dist_matrix[(v, u)] = UNREACHABLE_MATRIX_COST
                    time_matrix[(u, v)] = UNREACHABLE_MATRIX_COST
                    time_matrix[(v, u)] = UNREACHABLE_MATRIX_COST
                    path_matrix[(u, v)] = []
                    path_matrix[(v, u)] = []

        return dist_matrix, time_matrix, path_matrix
