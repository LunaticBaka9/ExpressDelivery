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
 * <p>严格对齐纯双向无向图语义：
 * - 道路默认双向对称写入，且支持通车状态（1-通车，0-封路/不可通行）；
 * - 连通性检测（BFS / DFS）仅沿通车道路（status == 1）遍历；
 * - 保留原有方法签名以兼容既有单元测试。
 */
public class WeightedAdjacencyGraph {

    /**
     * 邻接表中的边节点（单向链表结构）
     */
    public static class EdgeNode {
        private final String targetSiteNo;
        private double distance;
        private double baseTimeMin;
        private int status;
        private EdgeNode next;

        public EdgeNode(String targetSiteNo, double distance, double baseTimeMin, EdgeNode next) {
            this(targetSiteNo, distance, baseTimeMin, 1, next);
        }

        public EdgeNode(String targetSiteNo, double distance, double baseTimeMin, int status, EdgeNode next) {
            this.targetSiteNo = targetSiteNo;
            this.distance = distance;
            this.baseTimeMin = baseTimeMin;
            this.status = status;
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

        public int getStatus() {
            return status;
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
    public record NeighborEdge(String fromSiteNo, String toSiteNo, double distance, double baseTimeMin, int status) {
        public NeighborEdge(String fromSiteNo, String toSiteNo, double distance, double baseTimeMin) {
            this(fromSiteNo, toSiteNo, distance, baseTimeMin, 1);
        }
    }

    private final List<VertexEntry> vertices = new ArrayList<>();
    private final WaybillHashTable<Integer> indexTable = new WaybillHashTable<>();
    private int directedEdgeCount = 0;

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
     * 新增双向无向道路（兼容旧签名，内部统一按双向对称写入）。
     */
    public void addEdge(String fromSiteNo, String toSiteNo, double distance, double baseTimeMin, boolean bidirectional) {
        addUndirectedEdge(fromSiteNo, toSiteNo, distance, baseTimeMin, 1);
    }

    public void addUndirectedEdge(String siteA, String siteB, double distance, double baseTimeMin, int status) {
        if (siteA == null || siteB == null || siteA.equals(siteB)) {
            throw new IllegalArgumentException("路段起点与终点必须合法且不能相同");
        }
        if (distance <= 0 || baseTimeMin <= 0) {
            throw new IllegalArgumentException("路段距离和基准通行时间必须大于 0");
        }
        int normalizedStatus = (status == 0) ? 0 : 1;
        VertexEntry from = requireVertex(siteA);
        VertexEntry to = requireVertex(siteB);

        insertDirectedEdge(from, to.siteNo, distance, baseTimeMin, normalizedStatus);
        insertDirectedEdge(to, from.siteNo, distance, baseTimeMin, normalizedStatus);
    }

    /**
     * 对称更新无向道路通车状态（1-通车，0-封路）。
     */
    public boolean setEdgeStatus(String siteA, String siteB, int status) {
        int normalized = (status == 0) ? 0 : 1;
        Integer idxA = indexTable.get(siteA);
        Integer idxB = indexTable.get(siteB);
        if (idxA == null || idxB == null) {
            return false;
        }
        boolean updatedA = updateDirectedStatus(vertices.get(idxA), siteB, normalized);
        boolean updatedB = updateDirectedStatus(vertices.get(idxB), siteA, normalized);
        return updatedA && updatedB;
    }

    private boolean updateDirectedStatus(VertexEntry from, String targetNo, int status) {
        EdgeNode cur = from.firstEdge;
        while (cur != null) {
            if (cur.targetSiteNo.equals(targetNo)) {
                cur.status = status;
                return true;
            }
            cur = cur.next;
        }
        return false;
    }

    private void insertDirectedEdge(VertexEntry from, String targetNo, double distance, double baseTimeMin, int status) {
        EdgeNode cur = from.firstEdge;
        while (cur != null) {
            if (cur.targetSiteNo.equals(targetNo)) {
                throw new IllegalArgumentException("路段已存在: " + from.siteNo + " <-> " + targetNo);
            }
            cur = cur.next;
        }
        from.firstEdge = new EdgeNode(targetNo, distance, baseTimeMin, status, from.firstEdge);
        from.outDegree++;
        directedEdgeCount++;
    }

    public boolean removeEdge(String fromSiteNo, String toSiteNo, boolean bidirectional) {
        Integer fromIdx = indexTable.get(fromSiteNo);
        Integer toIdx = indexTable.get(toSiteNo);
        if (fromIdx == null || toIdx == null) {
            return false;
        }
        boolean removed = removeDirectedEdge(vertices.get(fromIdx), toSiteNo);
        removed = removeDirectedEdge(vertices.get(toIdx), fromSiteNo) || removed;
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

    public List<NeighborEdge> getNeighbors(String siteNo) {
        VertexEntry entry = requireVertex(siteNo);
        List<NeighborEdge> result = new ArrayList<>(entry.outDegree);
        EdgeNode cur = entry.firstEdge;
        while (cur != null) {
            result.add(new NeighborEdge(entry.siteNo, cur.targetSiteNo, cur.distance, cur.baseTimeMin, cur.status));
            cur = cur.next;
        }
        return result;
    }

    /**
     * 使用广度优先搜索（BFS）检测通车无向图是否全图连通，时间复杂度 O(V + E)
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
                if (edge.status == 1) {
                    Integer v = indexTable.get(edge.targetSiteNo);
                    if (v != null && !visited[v]) {
                        visited[v] = true;
                        queue.offer(v);
                    }
                }
                edge = edge.next;
            }
        }
        return visitedCount == n;
    }

    /**
     * 使用深度优先搜索（DFS）检测通车无向图是否全图连通
     */
    public boolean isConnectedDfs() {
        int n = vertices.size();
        if (n == 0) {
            return false;
        }
        boolean[] visited = new boolean[n];
        int visitedCount = dfsVisit(0, visited);
        return visitedCount == n;
    }

    private int dfsVisit(int u, boolean[] visited) {
        visited[u] = true;
        int count = 1;
        EdgeNode edge = vertices.get(u).firstEdge;
        while (edge != null) {
            if (edge.status == 1) {
                Integer v = indexTable.get(edge.targetSiteNo);
                if (v != null && !visited[v]) {
                    count += dfsVisit(v, visited);
                }
            }
            edge = edge.next;
        }
        return count;
    }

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
                if (edge.status == 1) {
                    Integer v = indexTable.get(edge.targetSiteNo);
                    if (v != null && !visited[v]) {
                        visited[v] = true;
                        queue.offer(v);
                    }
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

    public List<String> findIsolatedVertices() {
        List<String> isolated = new ArrayList<>();
        for (VertexEntry vertex : vertices) {
            boolean hasOpenEdge = false;
            EdgeNode edge = vertex.firstEdge;
            while (edge != null) {
                if (edge.status == 1) {
                    hasOpenEdge = true;
                    break;
                }
                edge = edge.next;
            }
            if (!hasOpenEdge) {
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

    public Map<String, Object> inspectMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("structure", "WeightedAdjacencyGraph (纯双向无向带权邻接表图)");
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
