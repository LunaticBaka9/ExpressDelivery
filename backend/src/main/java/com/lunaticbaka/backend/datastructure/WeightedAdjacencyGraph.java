package com.lunaticbaka.backend.datastructure;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * 自定义核心数据结构（一）：带权邻接表图（WeightedAdjacencyGraph）
 *
 * <p>设计理由与业务对应：
 * 快递配送网络属于典型的稀疏图（顶点数 V 为配送中心与商家站点，边数 E 为可达路段）。
 * 相比邻接矩阵 O(V^2) 的空间开销，手写链式邻接表仅占用 O(V + E) 空间，
 * 能高效支撑站点增删、邻接路段遍历、BFS 连通性检测以及孤立站点预警。
 *
 * <p>时间复杂度摘要：
 * - addVertex: O(1)
 * - addEdge / removeEdge: O(deg(u))
 * - isConnected (BFS): O(V + E)
 * - findIsolatedVertices: O(V)
 */
public class WeightedAdjacencyGraph {

    /**
     * 邻接表中的边节点（单向链表结构）
     */
    public static class EdgeNode {
        private final String targetSiteNo;
        private double distance;
        private double baseTimeMin;
        private EdgeNode next;

        public EdgeNode(String targetSiteNo, double distance, double baseTimeMin, EdgeNode next) {
            this.targetSiteNo = targetSiteNo;
            this.distance = distance;
            this.baseTimeMin = baseTimeMin;
            this.next = next;
        }

        public String getTargetSiteNo() {
            return targetSiteNo;
        }

        public double getDistance() {
            return distance;
        }

        public double getBaseTimeMin() {
            return baseTimeMin;
        }

        public EdgeNode getNext() {
            return next;
        }
    }

    /**
     * 顶点表条目
     */
    public static class VertexEntry {
        private final String siteNo;
        private final String siteName;
        private final String siteType;
        private final double coordX;
        private final double coordY;
        private EdgeNode firstEdge;
        private int outDegree;

        public VertexEntry(String siteNo, String siteName, String siteType, double coordX, double coordY) {
            this.siteNo = siteNo;
            this.siteName = siteName;
            this.siteType = siteType;
            this.coordX = coordX;
            this.coordY = coordY;
        }

        public String getSiteNo() {
            return siteNo;
        }

        public String getSiteName() {
            return siteName;
        }

        public String getSiteType() {
            return siteType;
        }

        public double getCoordX() {
            return coordX;
        }

        public double getCoordY() {
            return coordY;
        }

        public int getOutDegree() {
            return outDegree;
        }
    }

    /**
     * 邻接边只读视图对象
     */
    public record NeighborEdge(String fromSiteNo, String toSiteNo, double distance, double baseTimeMin) {
    }

    /**
     * 顶点索引表：通过自定义哈希表维护 siteNo -> 顶点数组下标的 O(1) 映射
     */
    private final List<VertexEntry> vertices = new ArrayList<>();
    private final WaybillHashTable<Integer> indexTable = new WaybillHashTable<>();
    private int directedEdgeCount = 0;

    /**
     * 新增站点顶点，时间复杂度 O(1)
     */
    public void addVertex(String siteNo, String siteName, String siteType, double coordX, double coordY) {
        if (siteNo == null || siteNo.isBlank()) {
            throw new IllegalArgumentException("站点编号不能为空");
        }
        if (siteName == null || siteName.isBlank()) {
            throw new IllegalArgumentException("站点名称不能为空");
        }
        if (indexTable.containsKey(siteNo)) {
            throw new IllegalArgumentException("站点编号已存在: " + siteNo);
        }
        int newIdx = vertices.size();
        vertices.add(new VertexEntry(siteNo.trim(), siteName.trim(),
                siteType == null ? "DELIVERY_POINT" : siteType.trim(), coordX, coordY));
        indexTable.put(siteNo.trim(), newIdx);
    }

    /**
     * 新增路段边，支持双向道路；时间复杂度 O(deg(from))
     */
    public void addEdge(String fromSiteNo, String toSiteNo, double distance, double baseTimeMin, boolean bidirectional) {
        if (fromSiteNo == null || toSiteNo == null || fromSiteNo.equals(toSiteNo)) {
            throw new IllegalArgumentException("路段起点与终点必须合法且不能相同");
        }
        if (distance <= 0 || baseTimeMin <= 0) {
            throw new IllegalArgumentException("路段距离和基准通行时间必须大于 0");
        }
        VertexEntry from = requireVertex(fromSiteNo);
        VertexEntry to = requireVertex(toSiteNo);

        insertDirectedEdge(from, to.siteNo, distance, baseTimeMin);
        if (bidirectional) {
            insertDirectedEdge(to, from.siteNo, distance, baseTimeMin);
        }
    }

    private void insertDirectedEdge(VertexEntry from, String targetNo, double distance, double baseTimeMin) {
        EdgeNode cur = from.firstEdge;
        while (cur != null) {
            if (cur.targetSiteNo.equals(targetNo)) {
                throw new IllegalArgumentException("路段已存在: " + from.siteNo + " -> " + targetNo);
            }
            cur = cur.next;
        }
        // 头插法写入邻接表，O(1)
        from.firstEdge = new EdgeNode(targetNo, distance, baseTimeMin, from.firstEdge);
        from.outDegree++;
        directedEdgeCount++;
    }

    /**
     * 删除路段边，时间复杂度 O(deg(from))
     */
    public boolean removeEdge(String fromSiteNo, String toSiteNo, boolean bidirectional) {
        Integer fromIdx = indexTable.get(fromSiteNo);
        Integer toIdx = indexTable.get(toSiteNo);
        if (fromIdx == null || toIdx == null) {
            return false;
        }
        boolean removed = removeDirectedEdge(vertices.get(fromIdx), toSiteNo);
        if (bidirectional) {
            removed = removeDirectedEdge(vertices.get(toIdx), fromSiteNo) || removed;
        }
        return removed;
    }

    private boolean removeDirectedEdge(VertexEntry from, String targetNo) {
        EdgeNode prev = null;
        EdgeNode cur = from.firstEdge;
        while (cur != null) {
            if (cur.targetSiteNo.equals(targetNo)) {
                if (prev == null) {
                    from.firstEdge = cur.next;
                } else {
                    prev.next = cur.next;
                }
                from.outDegree--;
                directedEdgeCount--;
                return true;
            }
            prev = cur;
            cur = cur.next;
        }
        return false;
    }

    /**
     * 获取某站点的所有出边，时间复杂度 O(deg(siteNo))
     */
    public List<NeighborEdge> getNeighbors(String siteNo) {
        VertexEntry entry = requireVertex(siteNo);
        List<NeighborEdge> result = new ArrayList<>(entry.outDegree);
        EdgeNode cur = entry.firstEdge;
        while (cur != null) {
            result.add(new NeighborEdge(entry.siteNo, cur.targetSiteNo, cur.distance, cur.baseTimeMin));
            cur = cur.next;
        }
        return result;
    }

    /**
     * 使用广度优先搜索（BFS）检测整个配送网络是否全图连通，时间复杂度 O(V + E)
     */
    public boolean isConnected() {
        int n = vertices.size();
        if (n == 0) {
            return false;
        }
        if (n == 1) {
            return true;
        }
        boolean[] visited = new boolean[n];
        Queue<Integer> queue = new ArrayDeque<>();
        visited[0] = true;
        queue.offer(0);
        int visitedCount = 0;

        while (!queue.isEmpty()) {
            int u = queue.poll();
            visitedCount++;
            EdgeNode edge = vertices.get(u).firstEdge;
            while (edge != null) {
                Integer v = indexTable.get(edge.targetSiteNo);
                if (v != null && !visited[v]) {
                    visited[v] = true;
                    queue.offer(v);
                }
                edge = edge.next;
            }
        }
        return visitedCount == n;
    }

    /**
     * 从指定中心出发，通过 BFS 找出所有不可达的孤立站点，时间复杂度 O(V + E)
     */
    public List<String> findUnreachableSites(String startSiteNo) {
        int n = vertices.size();
        if (n == 0) {
            return Collections.emptyList();
        }
        Integer startIdx = indexTable.get(startSiteNo);
        if (startIdx == null) {
            throw new IllegalArgumentException("起始站点不存在: " + startSiteNo);
        }
        boolean[] visited = new boolean[n];
        Queue<Integer> queue = new ArrayDeque<>();
        visited[startIdx] = true;
        queue.offer(startIdx);

        while (!queue.isEmpty()) {
            int u = queue.poll();
            EdgeNode edge = vertices.get(u).firstEdge;
            while (edge != null) {
                Integer v = indexTable.get(edge.targetSiteNo);
                if (v != null && !visited[v]) {
                    visited[v] = true;
                    queue.offer(v);
                }
                edge = edge.next;
            }
        }
        List<String> unreachable = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (!visited[i]) {
                unreachable.add(vertices.get(i).siteNo);
            }
        }
        return unreachable;
    }

    /**
     * 找出所有出度为 0 的孤立站点，时间复杂度 O(V)
     */
    public List<String> findIsolatedVertices() {
        List<String> isolated = new ArrayList<>();
        for (VertexEntry vertex : vertices) {
            if (vertex.outDegree == 0) {
                isolated.add(vertex.siteNo);
            }
        }
        return isolated;
    }

    public int getVertexCount() {
        return vertices.size();
    }

    public int getDirectedEdgeCount() {
        return directedEdgeCount;
    }

    public boolean containsVertex(String siteNo) {
        return siteNo != null && indexTable.containsKey(siteNo);
    }

    public List<VertexEntry> getVertices() {
        return Collections.unmodifiableList(vertices);
    }

    /**
     * 导出图运行指标，供前端监控面板与答辩演示使用
     */
    public Map<String, Object> inspectMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("structure", "WeightedAdjacencyGraph (自定义带权邻接表图)");
        metrics.put("vertexCount", getVertexCount());
        metrics.put("directedEdgeCount", getDirectedEdgeCount());
        metrics.put("connected", isConnected());
        metrics.put("isolatedSites", findIsolatedVertices());
        return metrics;
    }

    private VertexEntry requireVertex(String siteNo) {
        Integer idx = indexTable.get(siteNo);
        if (idx == null) {
            throw new IllegalArgumentException("站点不存在: " + siteNo);
        }
        return vertices.get(idx);
    }
}
