package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.dto.plan.PathSearchRequest;
import com.lunaticbaka.backend.dto.plan.PlanEdgeDto;
import com.lunaticbaka.backend.dto.plan.PlanNodeDto;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 验证 PlanOrchestrationService 对无向边的去重、对称规范化及与 AlgoClientService 的对接
 */
class PlanOrchestrationServiceTest {

    @Test
    void testNormalizesEdgesToPureUndirectedBeforeCallingAlgo() throws Exception {
        AtomicReference<String> capturedBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/algo/search", exchange -> {
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"reachable\":true,\"algorithm\":\"dijkstra\",\"path\":[\"A01\",\"B01\",\"C01\"],\"total_distance\":7.0,\"total_time_min\":14.0}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();

        try {
            AlgoClientService algoClient = new AlgoClientService("http://127.0.0.1:" + server.getAddress().getPort());
            PlanOrchestrationService orchestration = new PlanOrchestrationService(algoClient);

            PlanNodeDto n1 = new PlanNodeDto();
            n1.setSiteNo("A01");
            n1.setSiteName("中心");
            PlanNodeDto n2 = new PlanNodeDto();
            n2.setSiteNo("B01");
            n2.setSiteName("中转");
            PlanNodeDto n3 = new PlanNodeDto();
            n3.setSiteNo("C01");
            n3.setSiteName("终点");

            PlanEdgeDto e1 = new PlanEdgeDto();
            e1.setFromNo("B01");
            e1.setToNo("A01");
            e1.setDistance(3.0);
            e1.setBidirectional(false); // 即使前端误传 false，后端必须强行归约为纯双向无向图

            PlanEdgeDto e2 = new PlanEdgeDto();
            e2.setFromNo("B01");
            e2.setToNo("C01");
            e2.setDistance(4.0);
            e2.setStatus(1);

            PathSearchRequest req = new PathSearchRequest();
            req.setNodes(List.of(n1, n2, n3));
            req.setEdges(List.of(e1, e2));
            req.setStartNo("A01");
            req.setEndNo("C01");

            Map<String, Object> result = orchestration.searchPath(req);
            assertEquals(Boolean.TRUE, result.get("reachable"));
            assertTrue(capturedBody.get().contains("\"bidirectional\":true"), "actual body: " + capturedBody.get());
            assertTrue(capturedBody.get().contains("\"from_no\":\"A01\""), "actual body: " + capturedBody.get());
            assertTrue(capturedBody.get().contains("\"to_no\":\"B01\""), "actual body: " + capturedBody.get());
        } finally {
            server.stop(0);
        }
    }
}
