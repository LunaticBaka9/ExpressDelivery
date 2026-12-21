package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.datastructure.DeliveryRouteLinkedList;
import com.lunaticbaka.backend.datastructure.RouteStopNode;
import com.lunaticbaka.backend.dto.plan.PlanNodeDto;
import com.lunaticbaka.backend.dto.plan.RouteAdjustRequest;
import com.lunaticbaka.backend.dto.plan.RouteSnapshotDto;
import com.lunaticbaka.backend.graph.UndirectedRoadGraph;
import com.lunaticbaka.backend.model.ShortestPathResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 配送停靠链调度服务：
 * 负责将停靠序列构建为 {@link DeliveryRouteLinkedList} 双向链表，完成临时插单、撤单与局部调序的
 * 指针级边界校验，并支持结合 {@link UndirectedRoadGraph} 无向图最短路重算链表节点累计指标。
 */
@Service
public class RouteChainService {

    /**
     * 在后端使用双向链表构建并预执行目标车辆的局部调整操作，验证结构合法性后返回调整后的链表实例。
     */
    public DeliveryRouteLinkedList applyAdjustmentOnLinkedList(RouteAdjustRequest request) {
        if (request == null || request.getRoutes() == null || request.getRoutes().isEmpty()) {
            throw new BusinessException(400, "当前车辆路线快照不能为空");
        }
        if (request.getTargetVehicleId() == null || request.getTargetVehicleId().isBlank()) {
            throw new BusinessException(400, "必须指定待调整的目标车辆");
        }
        if (request.getOperation() == null || request.getOperation().isBlank()) {
            throw new BusinessException(400, "必须指定路线调整操作类型");
        }
        if (request.getSiteNo() == null || request.getSiteNo().isBlank()) {
            throw new BusinessException(400, "必须指定待操作站点编号");
        }

        Map<String, PlanNodeDto> nodeMap = new LinkedHashMap<>();
        if (request.getNodes() != null) {
            for (PlanNodeDto n : request.getNodes()) {
                if (n != null && n.getSiteNo() != null) {
                    nodeMap.put(n.getSiteNo(), n);
                }
            }
        }

        RouteSnapshotDto targetSnap = request.getRoutes().stream()
                .filter(r -> Objects.equals(r.getVehicleId(), request.getTargetVehicleId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(404, "未找到目标车辆路线: " + request.getTargetVehicleId()));

        List<String> seq = new ArrayList<>(targetSnap.getStopSequence() == null ? List.of() : targetSnap.getStopSequence());
        if (seq.isEmpty() && request.getCenterNo() != null) {
            seq.add(request.getCenterNo());
            seq.add(request.getCenterNo());
        }

        DeliveryRouteLinkedList linkedList = new DeliveryRouteLinkedList(targetSnap.getVehicleId());
        for (int i = 0; i < seq.size(); i++) {
            String no = seq.get(i);
            PlanNodeDto dto = nodeMap.get(no);
            String type = (i == 0 || i == seq.size() - 1) ? "CENTER"
                    : (dto != null && dto.getSiteType() != null ? dto.getSiteType() : "DELIVERY_POINT");
            RouteStopNode node = toStopNode(no, dto, type);
            linkedList.append(node);
        }

        String op = request.getOperation().trim().toUpperCase();
        String siteNo = request.getSiteNo().trim();
        try {
            switch (op) {
                case "INSERT_AFTER" -> {
                    PlanNodeDto dto = requireDeliveryNodeDto(nodeMap, siteNo, request.getCenterNo());
                    String anchor = (request.getAnchorSiteNo() == null || request.getAnchorSiteNo().isBlank())
                            ? request.getCenterNo() : request.getAnchorSiteNo().trim();
                    linkedList.insertAfter(anchor, toStopNode(siteNo, dto, "DELIVERY_POINT"));
                }
                case "INSERT_BEFORE" -> {
                    PlanNodeDto dto = requireDeliveryNodeDto(nodeMap, siteNo, request.getCenterNo());
                    String anchor = (request.getAnchorSiteNo() == null || request.getAnchorSiteNo().isBlank())
                            ? request.getCenterNo() : request.getAnchorSiteNo().trim();
                    linkedList.insertBefore(anchor, toStopNode(siteNo, dto, "DELIVERY_POINT"));
                }
                case "REMOVE" -> linkedList.removeBySiteNo(siteNo);
                case "MOVE_UP" -> linkedList.moveUp(siteNo);
                case "MOVE_DOWN" -> linkedList.moveDown(siteNo);
                case "SWAP" -> {
                    if (request.getAnchorSiteNo() == null || request.getAnchorSiteNo().isBlank()) {
                        throw new BusinessException(400, "互换顺序操作必须提供另一个站点编号");
                    }
                    linkedList.swap(siteNo, request.getAnchorSiteNo().trim());
                }
                default -> throw new BusinessException(400, "不支持的路线调整操作: " + op);
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw new BusinessException(400, ex.getMessage());
        }
        return linkedList;
    }

    /**
     * 结合无向图最短路重算双向链表各节点的分段距离、累计里程、累计载重与到达时间。
     */
    public void recalculateMetricsOnGraph(DeliveryRouteLinkedList linkedList, UndirectedRoadGraph graph) {
        if (linkedList == null || linkedList.isEmpty() || graph == null) {
            return;
        }
        double totalDist = 0.0;
        double totalTime = 0.0;
        double totalLoad = 0.0;

        RouteStopNode cur = linkedList.getHead();
        while (cur != null) {
            if (cur.getPrev() == null) {
                cur.setLegDistance(0.0);
                cur.setLegTimeMin(0.0);
                cur.setCumulativeDistance(0.0);
                cur.setCumulativeLoad(0.0);
                cur.setArrivalTimeMin(0.0);
                cur.setDepartureTimeMin(0.0);
                cur.setLegPath(List.of(cur.getSiteNo()));
            } else {
                ShortestPathResult sp = graph.shortestPath(cur.getPrev().getSiteNo(), cur.getSiteNo());
                if (sp.isReachable()) {
                    totalDist += sp.getTotalDistance();
                    totalTime += sp.getTotalTimeMin();
                    cur.setLegDistance(sp.getTotalDistance());
                    cur.setLegTimeMin(sp.getTotalTimeMin());
                    cur.setLegPath(sp.getSiteNos());
                } else {
                    totalDist += UndirectedRoadGraph.INF;
                    totalTime += UndirectedRoadGraph.INF;
                    cur.setLegDistance(UndirectedRoadGraph.INF);
                    cur.setLegTimeMin(UndirectedRoadGraph.INF);
                    cur.setLegPath(List.of());
                }

                boolean isReturnCenter = (cur == linkedList.getTail()) && "CENTER".equals(cur.getSiteType());
                if (!isReturnCenter) {
                    if (totalTime < cur.getEarliestMinute()) {
                        totalTime = cur.getEarliestMinute();
                    }
                    cur.setArrivalTimeMin(Math.round(totalTime * 100.0) / 100.0);
                    totalTime += cur.getServiceMin();
                    cur.setDepartureTimeMin(Math.round(totalTime * 100.0) / 100.0);
                    totalLoad += cur.getWeight();
                } else {
                    cur.setArrivalTimeMin(Math.round(totalTime * 100.0) / 100.0);
                    cur.setDepartureTimeMin(Math.round(totalTime * 100.0) / 100.0);
                }
                cur.setCumulativeDistance(Math.round(totalDist * 1000.0) / 1000.0);
                cur.setCumulativeLoad(Math.round(totalLoad * 100.0) / 100.0);
            }
            cur = cur.getNext();
        }
    }

    private static PlanNodeDto requireDeliveryNodeDto(
            Map<String, PlanNodeDto> nodeMap, String siteNo, String centerNo) {
        if (Objects.equals(siteNo, centerNo)) {
            throw new BusinessException(400, "不能将配送中心作为临时配送点插入");
        }
        PlanNodeDto dto = nodeMap.get(siteNo);
        if (dto == null) {
            throw new BusinessException(400, "待插入站点不在当前场景中: " + siteNo);
        }
        return dto;
    }

    private static RouteStopNode toStopNode(String siteNo, PlanNodeDto dto, String siteType) {
        RouteStopNode node = new RouteStopNode(siteNo, dto != null ? dto.getSiteName() : siteNo, siteType);
        if (dto != null) {
            node.setWeight(dto.getWeight() != null ? dto.getWeight() : 0.0);
            node.setPriority(dto.getPriority() != null ? dto.getPriority() : 1);
            node.setEarliestMinute(dto.getEarliestMinute() != null ? dto.getEarliestMinute() : 0);
            node.setLatestMinute(dto.getLatestMinute() != null ? dto.getLatestMinute() : 1440);
            node.setServiceMin(dto.getServiceMin() != null ? dto.getServiceMin() : 10.0);
        }
        return node;
    }
}
