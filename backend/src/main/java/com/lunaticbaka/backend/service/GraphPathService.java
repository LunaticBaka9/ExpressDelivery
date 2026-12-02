package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.graph.LogisticsGraph;
import com.lunaticbaka.backend.model.ShortestPathResult;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class GraphPathService {

    public boolean isConnected(LogisticsGraph graph) {
        int n = graph.getVexNum();
        if (n == 0) return false;
        List<List<Integer>> matrix = graph.getMatrix();
        boolean[] visited = new boolean[n];
        Queue<Integer> queue = new ArrayDeque<>();
        visited[0] = true;
        queue.offer(0);
        int count = 0;

        while (!queue.isEmpty()) {
            int u = queue.poll();
            count++;
            for (int v = 0; v < n; v++) {
                if (v != u && matrix.get(u).get(v) != LogisticsGraph.INF && !visited[v]) {
                    visited[v] = true;
                    queue.offer(v);
                }
            }
        }
        return count == n;
    }

    //  Dijkstra计算
    public ShortestPathResult shortestPathByIndex(LogisticsGraph graph, int start, int destination) {
        int n = graph.getVexNum();
        if (start < 0 || start >= n || destination < 0 || destination >= n) {
            throw new IllegalArgumentException("起点或终点下标越界");
        }
        List<List<Integer>> matrix = graph.getMatrix();
        int[] dist = new int[n];
        boolean[] visited = new boolean[n];
        int[] parent = new int[n];
        Arrays.fill(dist, LogisticsGraph.INF);
        Arrays.fill(parent, -1);
        dist[start] = 0;

        for (int iter = 0; iter < n; iter++) {
            int u = -1;
            int minDist = LogisticsGraph.INF;
            for (int j = 0; j < n; j++) {
                if (!visited[j] && dist[j] < minDist) {
                    minDist = dist[j];
                    u = j;
                }
            }
            if (u == -1) break;
            visited[u] = true;
            if (u == destination) break;

            for (int v = 0; v < n; v++) {
                int w = matrix.get(u).get(v);
                if (!visited[v] && w != LogisticsGraph.INF) {
                    if (w < 0) {
                        throw new IllegalStateException("Dijkstra 不支持负权边");
                    }
                    if (dist[u] + w < dist[v]) {
                        dist[v] = dist[u] + w;
                        parent[v] = u;
                    }
                }
            }
        }

        if (dist[destination] == LogisticsGraph.INF) {
            return new ShortestPathResult(false, List.of(), List.of(), LogisticsGraph.INF);
        }

        List<Integer> indices = new ArrayList<>();
        for (int cur = destination; cur != -1; cur = parent[cur]) {
            indices.add(cur);
        }
        Collections.reverse(indices);

        List<String> siteNos = indices.stream()
                .map(idx -> graph.getSites().get(idx).getSiteNo())
                .toList();
        return new ShortestPathResult(true, indices, siteNos, dist[destination]);
    }

    public ShortestPathResult shortestPathBySiteNo(LogisticsGraph graph, String startNo, String endNo) {
        int start = graph.locateVex(startNo);
        int end = graph.locateVex(endNo);
        if (start == -1 || end == -1) {
            throw new IllegalArgumentException("起点或终点站点编号不存在");
        }
        return shortestPathByIndex(graph, start, end);
    }
}
