"""
任务 1：搜索与规划模块（search/pathfinder.py）

模块职责：
    1. 将前端/Spring Boot 传入的节点列表与路段列表在内存中构建为带权邻接表；
    2. 应用预测模块输出的拥堵系数 traffic_factor，将基准通行时间缩放为实际通行时间；
    3. 实现 Dijkstra（无启发式）与 A*（欧氏距离启发式）最短路径搜索；
    4. 预计算任意两个配送点之间的“最短距离矩阵 / 实际耗时矩阵 / 展开路径矩阵”，
       供下游遗传算法（GA）与模拟退火（SA）在高频迭代中以 O(1) 查表调用。
"""

import heapq
import math
from typing import Dict, List, Tuple
from app.schemas import EdgeDTO, NodeDTO


class PathFinder:
    """带权路网最短路径搜索器（支持 Dijkstra 与 A*）"""
    def __init__(self, nodes: List[NodeDTO], edges: List[EdgeDTO], traffic_factor: float = 1.0):
        # 站点编号 -> 站点详情映射，便于 O(1) 读取坐标
        self.nodes: Dict[str, NodeDTO] = {n.site_no: n for n in nodes}
        # 邻接表：u -> [(邻居 v, 路段距离 km, 预测后的实际通行时间 min), ...]
        self.adj: Dict[str, List[Tuple[str, float, float]]] = {n.site_no: [] for n in nodes}
        self.traffic_factor = traffic_factor

        for edge in edges:
            # 防御性过滤：忽略端点不在当前节点集合中的无效边
            if edge.from_no not in self.adj or edge.to_no not in self.adj:
                continue
            # 未显式提供基准通行时间时，按默认车速 0.5 km/min（约 30 km/h）估算
            base_time = edge.base_time_min if edge.base_time_min is not None else edge.distance / 0.5
            # 融合 ML 预测的拥堵系数，得到动态通行时间
            actual_time = base_time * traffic_factor
            self.adj[edge.from_no].append((edge.to_no, edge.distance, actual_time))
            if edge.bidirectional:
                self.adj[edge.to_no].append((edge.from_no, edge.distance, actual_time))

    def _heuristic(self, u: str, v: str) -> float:
        """A* 启发式估价函数 h(u, v)：使用二维平面欧氏距离作为到终点的下界估计。"""
        nu, nv = self.nodes[u], self.nodes[v]
        return math.hypot(nu.coord_x - nv.coord_x, nu.coord_y - nv.coord_y)

    def shortest_path(
        self, start_no: str, end_no: str, algorithm: str = "dijkstra"
    ) -> Tuple[bool, List[str], float, float]:
        """
        基于最小堆（优先队列）的统一最短路径搜索框架：
        - Dijkstra：优先队列键 f(v) = g(v)（仅累计实际距离）
        - A*      ：优先队列键 f(v) = g(v) + h(v, end)（实际距离 + 启发式距离）

        时间复杂度：O((V + E) log V)
        返回值：(是否可达, 经过站点编号序列, 最短总距离, 对应实际总耗时)
        """
        if start_no not in self.nodes or end_no not in self.nodes:
            return False, [], float("inf"), float("inf")
        if start_no == end_no:
            return True, [start_no], 0.0, 0.0

        dist: Dict[str, float] = {start_no: 0.0}      # g(u)：起点到 u 的当前已知最短距离
        time_map: Dict[str, float] = {start_no: 0.0}  # 沿最短距离路径到达 u 的累计通行时间
        parent: Dict[str, str] = {}                   # 前驱指针表，用于搜索结束后回溯完整路径
        pq: List[Tuple[float, str]] = [(0.0, start_no)]
        visited = set()

        while pq:
            # 每次从最小堆弹出估价 f(u) 最小的未确定节点
            _, u = heapq.heappop(pq)
            if u in visited:
                continue
            visited.add(u)
            # 到达目标节点即可提前终止搜索
            if u == end_no:
                break

            # 遍历 u 的所有邻接边执行松弛操作（Relaxation）
            for v, edge_dist, edge_time in self.adj.get(u, []):
                new_dist = dist[u] + edge_dist
                if new_dist < dist.get(v, float("inf")):
                    dist[v] = new_dist
                    time_map[v] = time_map[u] + edge_time
                    parent[v] = u
                    # Dijkstra 启发项为 0；A* 加上到终点的欧氏距离估计
                    priority = new_dist + (self._heuristic(v, end_no) if algorithm == "astar" else 0.0)
                    heapq.heappush(pq, (priority, v))

        if end_no not in dist:
            return False, [], float("inf"), float("inf")

        # 顺着 parent 前驱字典从终点反向回溯到起点，再反转得到正向路径
        path = []
        cur = end_no
        while cur is not None:
            path.append(cur)
            cur = parent.get(cur)
        path.reverse()
        return True, path, dist[end_no], time_map[end_no]

    def build_all_pairs_matrix(
        self, target_nos: List[str]
    ) -> Tuple[Dict[Tuple[str, str], float], Dict[Tuple[str, str], float], Dict[Tuple[str, str], List[str]]]:
        """
        预先计算所有目标站点（配送中心 + 各配送点）之间的全源最短路径矩阵：
        - dist_matrix[(u, v)]：u 到 v 的最短物理距离
        - time_matrix[(u, v)]：u 到 v 的预测通行耗时
        - path_matrix[(u, v)]：u 到 v 经过的完整中间站点序列（供前端地图绘制折线）

        目的：将图搜索与 GA/SA 优化解耦，避免优化迭代内部重复跑图搜索。
        """
        dist_matrix: Dict[Tuple[str, str], float] = {}
        time_matrix: Dict[Tuple[str, str], float] = {}
        path_matrix: Dict[Tuple[str, str], List[str]] = {}
        for u in target_nos:
            for v in target_nos:
                reachable, path, d, t = self.shortest_path(u, v, algorithm="dijkstra")
                if reachable:
                    dist_matrix[(u, v)] = d
                    time_matrix[(u, v)] = t
                    path_matrix[(u, v)] = path
                else:
                    # 不可达路对赋予极大惩罚值 1e9，引导 GA/SA 自动避开
                    dist_matrix[(u, v)] = 1e9
                    time_matrix[(u, v)] = 1e9
                    path_matrix[(u, v)] = []
        return dist_matrix, time_matrix, path_matrix
