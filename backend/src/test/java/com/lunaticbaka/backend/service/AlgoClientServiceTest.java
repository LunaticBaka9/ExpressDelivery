package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.common.BusinessException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 验证 AlgoClientService 发送标准 HTTP/1.1 JSON 请求体及异常处理逻辑
 */
class AlgoClientServiceTest {

    @Test
    void testSearchAndPlanTransmitNonEmptyJsonBodyOverHttp11() throws Exception {
        AtomicReference<String> capturedMethod = new AtomicReference<>();
        AtomicReference<String> capturedContentType = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/algo/search", exchange -> {
            capturedMethod.set(exchange.getRequestMethod());
            capturedContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            capturedBody.set(new String(reqBytes, StandardCharsets.UTF_8));

            byte[] resp = "{\"reachable\":true,\"algorithm\":\"dijkstra\",\"path\":[\"A01\",\"B01\"],\"total_distance\":5.0,\"total_time_min\":10.0}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.createContext("/api/algo/plan", exchange -> {
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            if (reqBytes.length == 0) {
                byte[] err = "{\"detail\":[{\"type\":\"missing\",\"loc\":[\"body\"],\"msg\":\"Field required\",\"input\":null}]}"
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(422, err.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(err);
                }
                return;
            }
            byte[] resp = "{\"algorithm\":\"GA\",\"total_distance\":12.5}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();

        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            AlgoClientService client = new AlgoClientService(baseUrl);

            Map<String, Object> searchRes = client.searchPath(Map.of(
                    "nodes", List.of(Map.of("site_no", "A01")),
                    "edges", List.of(),
                    "start_no", "A01",
                    "end_no", "B01",
                    "algorithm", "dijkstra"
            ));
            assertEquals("POST", capturedMethod.get());
            assertNotNull(capturedContentType.get());
            assertTrue(capturedContentType.get().contains("application/json"));
            assertTrue(capturedBody.get().contains("\"start_no\":\"A01\""));
            assertEquals(Boolean.TRUE, searchRes.get("reachable"));

            Map<String, Object> planRes = client.runPlan(Map.of("center_no", "A01", "algorithm", "GA"));
            assertEquals("GA", planRes.get("algorithm"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void testThrows503WhenAlgoServiceUnreachable() throws IOException {
        int unusedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            unusedPort = socket.getLocalPort();
        }
        AlgoClientService client = new AlgoClientService("http://127.0.0.1:" + unusedPort);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> client.searchPath(Map.of("start_no", "A01")));
        assertEquals(503, ex.getCode());
    }

    @Test
    void testTranslates422ResponseToBusinessException() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/algo/search", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] err = "{\"detail\":[{\"msg\":\"Field required\"}]}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(422, err.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(err);
            }
        });
        server.start();
        try {
            AlgoClientService client = new AlgoClientService("http://127.0.0.1:" + server.getAddress().getPort());
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> client.searchPath(Map.of("start_no", "A01")));
            assertEquals(422, ex.getCode());
            assertTrue(ex.getMessage().contains("Field required"));
        } finally {
            server.stop(0);
        }
    }
}
