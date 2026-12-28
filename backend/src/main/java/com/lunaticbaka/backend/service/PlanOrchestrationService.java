package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.dto.plan.*;
import com.lunaticbaka.backend.graph.UndirectedRoadGraph;
import com.lunaticbaka.backend.model.SiteNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 配送规划与路网编排服务：
 * 1. 严格校验并规范化纯双向无向图节点与道路边（对称性、通车状态、去重）；
 * 2. 在后端侧构建 {@link UndirectedRoadGraph} 进行快速预校验；
 * 3. 调用 {@link AlgoClientService} 转发给独立 Python 算法微服务完成搜索、预测、规则与 GA/SA 计算。
 */
@Service
public class PlanOrchestrationService {

    private final AlgoClientService algoClientService;
    private final RouteChainService routeChainService;

    public PlanOrchestrationService(AlgoClientService algoClientService) {
        this(algoClientService, new RouteChainService());
    }

    @Autowired
    public PlanOrchestrationService(AlgoClientService algoClientService, RouteChainService routeChainService) {
        this.algoClientService = algoClientService;
        this.routeChainService = routeChainService;
    }

    public Map<String, Object> searchPath(PathSearchRequest request) {
        if (request == null || request.getNodes() == null || request.getNodes().isEmpty()) {
            throw new BusinessException(400, "路网节点列表不能为空");
        }
        request.setEdges(normalizeUndirectedEdges(request.getEdges()));
        UndirectedRoadGraph graph = buildUndirectedGraph(request.getNodes(), request.getEdges());
        if (!graph.isSymmetric()) {
            throw new BusinessException(500, "无向邻接矩阵对称性校验失败");
        }
        return algoClientService.searchPath(request);
    }

    public Map<String, Object> checkConnectivity(ConnectivityCheckRequest request) {
        if (request == null || request.getNodes() == null || request.getNodes().isEmpty()) {
            throw new BusinessException(400, "路网节点列表不能为空");
        }
        request.setEdges(normalizeUndirectedEdges(request.getEdges()));
        return algoClientService.checkConnectivity(request);
    }

    private void normalizePlan(DeliveryPlanRequest request) {
        if (request == null || request.getNodes() == null || request.getNodes().isEmpty()) {
            throw new BusinessException(400, "规划节点列表不能为空");
        }
        if (request.getCenterNo() == null || request.getCenterNo().isBlank()) {
            throw new BusinessException(400, "配送中心站点编号不能为空");
        }
        double speed = resolveVehicleSpeed(request.getVehicleSpeed(), request.getVehicles());
        double capacity = resolveMaxCapacity(request.getMaxCapacity(), request.getVehicles());
        request.setVehicleSpeed(speed);
        request.setMaxCapacity(capacity);
        request.setEdges(normalizeUndirectedEdges(request.getEdges(), speed));
    }

    public Map<String, Object> analyze(String mode, AnalysisRequest input) {
        if (input.plan() != null) {
            normalizePlan(input.plan());
        }
        return algoClientService.analyze(mode, input);
    }

    public Map<String, Object> runPlan(DeliveryPlanRequest request) {
        normalizePlan(request);
        return algoClientService.runPlan(request);
    }

    /**
     * 基于双向链表结构对指定车辆路线执行临时插单、撤单或顺序调整，并转发算法微服务完成全链路重算。
     */
    public Map<String, Object> adjustRoute(RouteAdjustRequest request) {
        if (request == null || request.getNodes() == null || request.getNodes().isEmpty()) {
            throw new BusinessException(400, "节点列表不能为空");
        }
        double speed = resolveVehicleSpeed(request.getVehicleSpeed(), request.getVehicles());
        double capacity = resolveMaxCapacity(request.getMaxCapacity(), request.getVehicles());
        request.setVehicleSpeed(speed);
        request.setMaxCapacity(capacity);
        request.setEdges(normalizeUndirectedEdges(request.getEdges(), speed));
        // 1) 在后端通过 DeliveryRouteLinkedList 执行指针级结构预校验
        routeChainService.applyAdjustmentOnLinkedList(request);
        // 2) 调用算法微服务结合无向图最短路、预测路况与规则引擎完成重算
        return algoClientService.adjustRoute(request);
    }

    private double resolveMaxCapacity(Double maxCapacity, List<PlanVehicleDto> vehicles) {
        if (maxCapacity != null) {
            if (maxCapacity <= 0) {
                throw new BusinessException(400, "单车最大载重必须大于 0");
            }
            return maxCapacity;
        }
        if (vehicles != null && !vehicles.isEmpty() && vehicles.get(0).getMaxLoad() != null
                && vehicles.get(0).getMaxLoad() > 0) {
            return vehicles.get(0).getMaxLoad();
        }
        return 100.0;
    }

    private double resolveVehicleSpeed(Double vehicleSpeed, List<PlanVehicleDto> vehicles) {
        if (vehicleSpeed != null) {
            if (vehicleSpeed <= 0) {
                throw new BusinessException(400, "平均行驶速度必须大于 0");
            }
            return vehicleSpeed;
        }
        if (vehicles != null && !vehicles.isEmpty() && vehicles.get(0).getSpeedKmPerMin() != null
                && vehicles.get(0).getSpeedKmPerMin() > 0) {
            return vehicles.get(0).getSpeedKmPerMin();
        }
        return 0.5;
    }

    public List<PlanEdgeDto> normalizeUndirectedEdges(List<PlanEdgeDto> edges) {
        return normalizeUndirectedEdges(edges, 0.5);
    }

    /**
     * 将道路列表规范化为纯双向无向边：
     * - 忽略自环与空端点；
     * - 按无向对 {min, max} 去重（后写入状态覆盖前者）；
     * - 强制 bidirectional = true，规范化 status (1-通车, 0-封路) 与预留字段默认值。
     */
    public List<PlanEdgeDto> normalizeUndirectedEdges(List<PlanEdgeDto> edges, double defaultSpeedKmPerMin) {
        if (edges == null || edges.isEmpty()) {
            return List.of();
        }
        double safeSpeed = defaultSpeedKmPerMin > 0 ? defaultSpeedKmPerMin : 0.5;
        Map<String, PlanEdgeDto> uniqueMap = new LinkedHashMap<>();
        for (PlanEdgeDto raw : edges) {
            if (raw == null || raw.getFromNo() == null || raw.getToNo() == null) {
                continue;
            }
            String a = raw.getFromNo().trim();
            String b = raw.getToNo().trim();
            if (a.isBlank() || b.isBlank() || a.equals(b)) {
                continue;
            }
            if (raw.getDistance() == null || raw.getDistance() <= 0) {
                throw new BusinessException(400, "路段 " + a + " <-> " + b + " 的距离必须大于 0");
            }
            String first = a.compareTo(b) <= 0 ? a : b;
            String second = a.compareTo(b) <= 0 ? b : a;
            String key = first + "::" + second;

            PlanEdgeDto normalized = new PlanEdgeDto();
            normalized.setFromNo(first);
            normalized.setToNo(second);
            normalized.setDistance(raw.getDistance());
            normalized.setBaseTimeMin(raw.getBaseTimeMin() != null && raw.getBaseTimeMin() > 0
                    ? raw.getBaseTimeMin()
                    : Math.round((raw.getDistance() / safeSpeed) * 100.0) / 100.0);
            normalized.setStatus((raw.getStatus() != null && raw.getStatus() == 0) ? 0 : 1);
            normalized.setBidirectional(true);
            normalized.setRoadLevel(raw.getRoadLevel() == null || raw.getRoadLevel().isBlank()
                    ? "NORMAL" : raw.getRoadLevel().trim());
            normalized.setTrafficFactor(raw.getTrafficFactor() != null && raw.getTrafficFactor() > 0
                    ? raw.getTrafficFactor() : 1.0);
            normalized.setGeometry(raw.getGeometry());
            uniqueMap.put(key, normalized);
        }
        return new ArrayList<>(uniqueMap.values());
    }

    public UndirectedRoadGraph buildUndirectedGraph(List<PlanNodeDto> nodes, List<PlanEdgeDto> edges) {
        List<SiteNode> siteNodes = new ArrayList<>();
        if (nodes != null) {
            for (PlanNodeDto n : nodes) {
                if (n == null || n.getSiteNo() == null) continue;
                SiteNode s = new SiteNode(n.getSiteNo(), n.getSiteName(), n.getSiteType());
                s.setCoordX(n.getCoordX() != null ? n.getCoordX() : 0.0);
                s.setCoordY(n.getCoordY() != null ? n.getCoordY() : 0.0);
                s.setLongitude(n.getLongitude());
                s.setLatitude(n.getLatitude());
                s.setCoordType(n.getCoordType() != null ? n.getCoordType() : "SIMULATED");
                siteNodes.add(s);
            }
        }
        List<UndirectedRoadGraph.UndirectedEdgeSpec> edgeSpecs = new ArrayList<>();
        if (edges != null) {
            for (PlanEdgeDto e : edges) {
                edgeSpecs.add(new UndirectedRoadGraph.UndirectedEdgeSpec(
                        e.getFromNo(),
                        e.getToNo(),
                        e.getDistance() != null ? e.getDistance() : 0.0,
                        e.getBaseTimeMin(),
                        e.getStatus() != null ? e.getStatus() : 1,
                        e.getTrafficFactor() != null ? e.getTrafficFactor() : 1.0
                ));
            }
        }
        UndirectedRoadGraph graph = new UndirectedRoadGraph();
        graph.buildFrom(siteNodes, edgeSpecs);
        return graph;
    }
}
