package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.dto.plan.PlanEdgeDto;
import com.lunaticbaka.backend.dto.plan.PlanNodeDto;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 路网可达性体检（BFS + 循环队列）业务测试
 */
class NetworkReachabilityServiceTest {

    private final NetworkReachabilityService service = new NetworkReachabilityService();

    private PlanNodeDto node(String no, String type) {
        PlanNodeDto dto = new PlanNodeDto();
        dto.setSiteNo(no);
        dto.setSiteName(no);
        dto.setSiteType(type);
        return dto;
    }

    private PlanEdgeDto edge(String from, String to, double distance, int status) {
        PlanEdgeDto dto = new PlanEdgeDto();
        dto.setFromNo(from);
        dto.setToNo(to);
        dto.setDistance(distance);
        dto.setStatus(status);
        return dto;
    }

    @Test
    void testDetectsUnreachableSitesAfterRoadClosure() {
        List<PlanNodeDto> nodes = List.of(
                node("DC01", "CENTER"),
                node("M01", "DELIVERY_POINT"),
                node("M02", "DELIVERY_POINT"),
                node("M03", "DELIVERY_POINT")
        );
        List<PlanEdgeDto> edges = new ArrayList<>(List.of(
                edge("DC01", "M01", 3.0, 1),
                edge("M01", "M02", 2.0, 1),
                edge("M02", "M03", 4.0, 0) // 封路
        ));

        Map<String, Object> report = service.inspectReachability("DC01", nodes, edges);
        assertEquals(true, report.get("valid"));
        assertEquals(false, report.get("fullyConnected"));
        assertEquals(List.of("M03"), report.get("unreachableSites"));
        assertEquals(3, report.get("reachableCount"));
        assertNotNull(report.get("queueMetrics"));
    }

    @Test
    void testDetectsIsolatedVertexAndMissingCenter() {
        List<PlanNodeDto> nodes = List.of(node("DC01", "CENTER"), node("X01", "DELIVERY_POINT"));
        List<PlanEdgeDto> edges = List.of(edge("DC01", "M01", 1.0, 1));

        Map<String, Object> report = service.inspectReachability("DC01", nodes, edges);
        assertEquals(true, report.get("valid"));
        assertEquals(List.of("X01"), report.get("unreachableSites"));
        assertEquals(2, ((List<?>) report.get("isolatedSites")).size());
        assertTrue(((List<?>) report.get("isolatedSites")).containsAll(List.of("DC01", "X01")));

        Map<String, Object> invalid = service.inspectReachability("NOT_EXIST", nodes, edges);
        assertEquals(false, invalid.get("valid"));
    }

    @Test
    void testFullyConnectedNetwork() {
        List<PlanNodeDto> nodes = List.of(
                node("DC01", "CENTER"),
                node("M01", "DELIVERY_POINT"),
                node("M02", "DELIVERY_POINT")
        );
        List<PlanEdgeDto> edges = List.of(
                edge("DC01", "M01", 1.5, 1),
                edge("M01", "M02", 2.5, 1)
        );
        Map<String, Object> report = service.inspectReachability("DC01", nodes, edges);
        assertEquals(true, report.get("fullyConnected"));
        assertEquals(3, report.get("reachableCount"));
    }
}
