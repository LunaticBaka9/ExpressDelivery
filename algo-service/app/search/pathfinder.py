import heapq
import math
from typing import Dict, List, Tuple
from app.schemas import EdgeDTO, NodeDTO


class PathFinder:
    """任务1：搜索与规划 —— 支持 Dijkstra 与 A* 最短路径搜索及距离矩阵构建"""

    def __init__(self, nodes: List[NodeDTO], edges: List[EdgeDTO], traffic_factor: float = 1.0):
        self.nodes: Dict[str, NodeDTO] = {n.site_no: n for n in nodes}
        self.adj: Dict[str, List[Tuple[str, float, float]]] = {n.site_no: [] for n in nodes}
        self.traffic_factor = traffic_factor

        for edge in edges:
            if edge.from_no not in self.adj or edge.to_no not in self.adj:
                continue
            base_time = edge.base_time_min if edge.base_time_min is not None else edge.distance / 0.5
            actual_time = base_time * traffic_factor
            self.adj[edge.from_no].append((edge.to_no, edge.distance, actual_time))
            if edge.bidirectional:
                self.adj[edge.to_no].append((edge.from_no, edge.distance, actual_time))

    def _heuristic(self, u: str, v: str) -> float:
        nu, nv = self.nodes[u], self.nodes[v]
        return math.hypot(nu.coord_x - nv.coord_x, nu.coord_y - nv.coord_y)

    def shortest_path(
        self, start_no: str, end_no: str, algorithm: str = "dijkstra"
    ) -> Tuple[bool, List[str], float, float]:
        if start_no not in self.nodes or end_no not in self.nodes:
            return False, [], float("inf"), float("inf")
        if start_no == end_no:
            return True, [start_no], 0.0, 0.0

        dist: Dict[str, float] = {start_no: 0.0}
        time_map: Dict[str, float] = {start_no: 0.0}
        parent: Dict[str, str] = {}
        pq: List[Tuple[float, str]] = [(0.0, start_no)]
        visited = set()

        while pq:
            _, u = heapq.heappop(pq)
            if u in visited:
                continue
            visited.add(u)
            if u == end_no:
                break

            for v, edge_dist, edge_time in self.adj.get(u, []):
                new_dist = dist[u] + edge_dist
                if new_dist < dist.get(v, float("inf")):
                    dist[v] = new_dist
                    time_map[v] = time_map[u] + edge_time
                    parent[v] = u
                    priority = new_dist + (self._heuristic(v, end_no) if algorithm == "astar" else 0.0)
                    heapq.heappush(pq, (priority, v))

        if end_no not in dist:
            return False, [], float("inf"), float("inf")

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
                    dist_matrix[(u, v)] = 1e9
                    time_matrix[(u, v)] = 1e9
                    path_matrix[(u, v)] = []
        return dist_matrix, time_matrix, path_matrix
