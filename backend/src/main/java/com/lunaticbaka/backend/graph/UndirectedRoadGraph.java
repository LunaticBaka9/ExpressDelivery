package com.lunaticbaka.backend.graph;

import com.lunaticbaka.backend.datastructure.DispatchCircularQueue;
import com.lunaticbaka.backend.model.ShortestPathResult;
import com.lunaticbaka.backend.model.SiteNode;

import java.util.*;

/**
 * 【数据结构：二维数组（邻接矩阵）+ 哈希表（编号索引）+ 循环队列（BFS）】
 *
 * <p>纯双向无向图邻接矩阵模型：
 * 1. 所有节点（配送中心与配送点）统一纳入图顶点索引 0 .. V-1；
 * 2. 【数据结构：二维动态数组】对称存储邻接矩阵 {@code double[V][V]}：matrix[u][v] == matrix[v][u]；
 * 3. 支持道路通车状态（1-通车，0-封路/不可通行），封路或无连线节点对为 INF；
 * 4. 【数据结构：循环队列】BFS 连通性检测使用自定义 {@link DispatchCircularQueue} 按层遍历；
 * 5. 提供 DFS 递归连通性检测与基于无向邻接矩阵的 Dijkstra 最短路搜索（含中转节点序列）。
 */
public class UndirectedRoadGraph {

    public static final double INF = 1e12;

    private final List<SiteNode> sites = new ArrayList<>();
    /** 【数据结构：哈希表】站点编号 -> 顶点下标 的 O(1) 映射索引 */
    private final Map<String, Integer> siteIndexMap = new LinkedHashMap<>();
    /** 【数据结构：二维数组】距离与通行时间的对称邻接矩阵 */
    private double[][] distMatrix = new double[0][0];
    private double[][] timeMatrix = new double[0][0];
    private int openEdgeCount = 0;
    private int closedEdgeCount = 0;

    public void buildFrom(List<SiteNode> nodes, List<UndirectedEdgeSpec> edges) {
        sites.clear();
        siteIndexMap.clear();
        openEdgeCount = 0;
        closedEdgeCount = 0;

        if (nodes != null) {
            for (SiteNode node : nodes) {
                if (node == null || node.getSiteNo() == null || node.getSiteNo().isBlank()) {
                    continue;
                }
                String key = node.getSiteNo().trim();
                if (!siteIndexMap.containsKey(key)) {
                    siteIndexMap.put(key, sites.size());
                    sites.add(node);
                }
            }
        }

        int n = sites.size();
        distMatrix = new double[n][n];
        timeMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            Arrays.fill(distMatrix[i], INF);
            Arrays.fill(timeMatrix[i], INF);
            distMatrix[i][i] = 0.0;
            timeMatrix[i][i] = 0.0;
        }

        if (edges == null) {
            return;
        }

        Map<Long, UndirectedEdgeSpec> uniqueEdges = new LinkedHashMap<>();
        for (UndirectedEdgeSpec edge : edges) {
            if (edge == null || edge.fromNo() == null || edge.toNo() == null) {
                continue;
            }
            Integer u = siteIndexMap.get(edge.fromNo().trim());
            Integer v = siteIndexMap.get(edge.toNo().trim());
            if (u == null || v == null || Objects.equals(u, v)) {
                continue;
            }
            int a = Math.min(u, v);
            int b = Math.max(u, v);
            long pairKey = (((long) a) << 32) | (b & 0xffffffffL);
            uniqueEdges.put(pairKey, edge);
        }

        for (Map.Entry<Long, UndirectedEdgeSpec> entry : uniqueEdges.entrySet()) {
            int u = (int) (entry.getKey() >> 32);
            int v = (int) (long) entry.getKey();
            UndirectedEdgeSpec edge = entry.getValue();
            if (edge.status() != 1) {
                closedEdgeCount++;
                distMatrix[u][v] = INF;
                distMatrix[v][u] = INF;
                timeMatrix[u][v] = INF;
                timeMatrix[v][u] = INF;
                continue;
            }
            if (edge.distance() <= 0) {
                continue;
            }
            double baseTime = edge.baseTimeMin() != null && edge.baseTimeMin() > 0
                    ? edge.baseTimeMin()
                    : edge.distance() / 0.5;
            double actualTime = baseTime * (edge.trafficFactor() > 0 ? edge.trafficFactor() : 1.0);

            // 严格对称存储
            distMatrix[u][v] = edge.distance();
            distMatrix[v][u] = edge.distance();
            timeMatrix[u][v] = actualTime;
            timeMatrix[v][u] = actualTime;
            openEdgeCount++;
        }
    }

    public boolean isSymmetric() {
        int n = sites.size();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (Double.compare(distMatrix[i][j], distMatrix[j][i]) != 0) {
                    return false;
                }
                if (Double.compare(timeMatrix[i][j], timeMatrix[j][i]) != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    public boolean isConnectedBfs() {
        int n = sites.size();
        if (n == 0) return false;
        if (n == 1) return true;
        boolean[] visited = new boolean[n];
        // 【数据结构：自定义循环数组队列】BFS 按层扩展，FIFO 保证先访问离起点更近的顶点
        DispatchCircularQueue<Integer> queue = new DispatchCircularQueue<>(Math.max(n, 4));
        visited[0] = true;
        queue.enqueue(0);
        int count = 0;
        while (!queue.isEmpty()) {
            int u = queue.dequeue();
            count++;
            for (int v = 0; v < n; v++) {
                if (v != u && distMatrix[u][v] < INF && !visited[v]) {
                    visited[v] = true;
                    queue.enqueue(v);
                }
            }
        }
        return count == n;
    }

    public boolean isConnectedDfs() {
        int n = sites.size();
        if (n == 0) return false;
        boolean[] visited = new boolean[n];
        return dfsCount(0, visited) == n;
    }

    private int dfsCount(int u, boolean[] visited) {
        visited[u] = true;
        int count = 1;
        for (int v = 0; v < sites.size(); v++) {
            if (v != u && distMatrix[u][v] < INF && !visited[v]) {
                count += dfsCount(v, visited);
            }
        }
        return count;
    }

    public ShortestPathResult shortestPath(String startNo, String endNo) {
        Integer start = siteIndexMap.get(startNo);
        Integer end = siteIndexMap.get(endNo);
        int n = sites.size();
        if (start == null || end == null) {
            return new ShortestPathResult(false, List.of(), List.of(), -1.0, -1.0);
        }
        if (Objects.equals(start, end)) {
            return new ShortestPathResult(true, List.of(start), List.of(startNo), 0.0, 0.0);
        }

        double[] dist = new double[n];
        double[] time = new double[n];
        int[] parent = new int[n];
        boolean[] visited = new boolean[n];
        Arrays.fill(dist, INF);
        Arrays.fill(time, INF);
        Arrays.fill(parent, -1);
        dist[start] = 0.0;
        time[start] = 0.0;

        for (int iter = 0; iter < n; iter++) {
            int u = -1;
            double best = INF;
            for (int i = 0; i < n; i++) {
                if (!visited[i] && dist[i] < best) {
                    best = dist[i];
                    u = i;
                }
            }
            if (u == -1) break;
            visited[u] = true;
            if (u == end) break;

            for (int v = 0; v < n; v++) {
                if (!visited[v] && distMatrix[u][v] < INF) {
                    double candDist = dist[u] + distMatrix[u][v];
                    if (candDist < dist[v]) {
                        dist[v] = candDist;
                        time[v] = time[u] + timeMatrix[u][v];
                        parent[v] = u;
                    }
                }
            }
        }

        if (dist[end] >= INF) {
            return new ShortestPathResult(false, List.of(), List.of(), -1.0, -1.0);
        }

        List<Integer> indices = new ArrayList<>();
        for (int cur = end; cur != -1; cur = parent[cur]) {
            indices.add(cur);
        }
        Collections.reverse(indices);
        List<String> siteNos = indices.stream().map(i -> sites.get(i).getSiteNo()).toList();
        return new ShortestPathResult(true, indices, siteNos,
                Math.round(dist[end] * 1000.0) / 1000.0,
                Math.round(time[end] * 100.0) / 100.0);
    }

    public int getVertexCount() {
        return sites.size();
    }

    public int getOpenEdgeCount() {
        return openEdgeCount;
    }

    public int getClosedEdgeCount() {
        return closedEdgeCount;
    }

    public double[][] getDistMatrix() {
        return distMatrix;
    }

    public record UndirectedEdgeSpec(
            String fromNo,
            String toNo,
            double distance,
            Double baseTimeMin,
            int status,
            double trafficFactor
    ) {
    }
}
