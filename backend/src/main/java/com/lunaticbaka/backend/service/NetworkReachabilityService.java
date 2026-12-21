package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.datastructure.DispatchCircularQueue;
import com.lunaticbaka.backend.dto.plan.PlanEdgeDto;
import com.lunaticbaka.backend.dto.plan.PlanNodeDto;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 路网可达性体检服务（【数据结构：循环数组队列 + BFS 广度优先搜索】的实际业务应用）
 *
 * <p>业务背景：调度员在发起配送规划前，需要快速确认“所有配送点是否都能从配送中心通车到达”。
 * 若存在孤岛站点（修路封路、数据缺失），直接调用算法微服务会得到不可行方案。
 * 本服务使用自定义循环队列 {@link DispatchCircularQueue} 执行 BFS，
 * 在毫秒级内找出全部不可达站点与孤立站点（度数为 0 的顶点），作为规划前的业务前置校验。
 */
@Service
public class NetworkReachabilityService {

    /**
     * BFS 可达性分析。
     *
     * @param centerNo 配送中心站点编号
     * @param nodes    路网节点列表
     * @param edges    路网道路列表（仅 status == 1 的通车道路参与遍历）
     * @return 包含可达站点数、不可达站点、孤立站点及队列运行指标的体检报告
     */
    public Map<String, Object> inspectReachability(String centerNo, List<PlanNodeDto> nodes, List<PlanEdgeDto> edges) {
        Map<String, List<String>> adjacency = new HashMap<>();
        if (nodes != null) {
            for (PlanNodeDto node : nodes) {
                if (node != null && node.getSiteNo() != null && !node.getSiteNo().isBlank()) {
                    adjacency.computeIfAbsent(node.getSiteNo().trim(), k -> new ArrayList<>());
                }
            }
        }
        if (edges != null) {
            for (PlanEdgeDto edge : edges) {
                if (edge == null || edge.getFromNo() == null || edge.getToNo() == null) {
                    continue;
                }
                // 封路（status == 0）不参与连通性计算
                if (edge.getStatus() != null && edge.getStatus() == 0) {
                    continue;
                }
                String a = edge.getFromNo().trim();
                String b = edge.getToNo().trim();
                if (a.equals(b) || !adjacency.containsKey(a) || !adjacency.containsKey(b)) {
                    continue;
                }
                adjacency.get(a).add(b);
                adjacency.get(b).add(a);
            }
        }

        Map<String, Object> report = new LinkedHashMap<>();
        if (centerNo == null || !adjacency.containsKey(centerNo)) {
            report.put("valid", false);
            report.put("message", "配送中心站点不存在于路网节点中");
            return report;
        }

        // 【循环队列 + BFS】按层扩展，保证先访问跳数更少的站点
        Set<String> visited = new HashSet<>();
        DispatchCircularQueue<String> queue = new DispatchCircularQueue<>(Math.max(adjacency.size(), 4));
        visited.add(centerNo);
        queue.enqueue(centerNo);
        while (!queue.isEmpty()) {
            String current = queue.dequeue();
            for (String next : adjacency.getOrDefault(current, List.of())) {
                if (visited.add(next)) {
                    queue.enqueue(next);
                }
            }
        }

        List<String> unreachable = new ArrayList<>();
        List<String> isolated = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : adjacency.entrySet()) {
            if (!entry.getKey().equals(centerNo) && !visited.contains(entry.getKey())) {
                unreachable.add(entry.getKey());
            }
            if (entry.getValue().isEmpty()) {
                isolated.add(entry.getKey());
            }
        }

        report.put("valid", true);
        report.put("centerNo", centerNo);
        report.put("vertexCount", adjacency.size());
        report.put("reachableCount", visited.size());
        report.put("unreachableSites", unreachable);
        report.put("isolatedSites", isolated);
        report.put("fullyConnected", unreachable.isEmpty());
        report.put("queueMetrics", queue.inspectMetrics());
        return report;
    }
}
