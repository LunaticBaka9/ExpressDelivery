package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.Map;

/**
 * Python 算法微服务（algo-service）HTTP 调用客户端
 *
 * <p>显式使用 {@link SimpleClientHttpRequestFactory} 发送标准 HTTP/1.1 请求并携带精确 Content-Length，
 * 避免 JDK HttpClient 默认尝试 HTTP/2 (h2c) 升级导致 Uvicorn/FastAPI 丢失请求体（422 input: null）。
 */
@Service
public class AlgoClientService {

    private final RestClient restClient;

    public AlgoClientService(@Value("${algo.service.base-url:http://localhost:8000}") String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(30));

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(baseUrl)
                .build();
    }

    public Map<String, Object> searchPath(Object requestBody) {
        return postForMap("/api/algo/search", requestBody);
    }

    public Map<String, Object> checkConnectivity(Object requestBody) {
        return postForMap("/api/algo/connectivity", requestBody);
    }

    public Map<String, Object> runPlan(Object requestBody) {
        return postForMap("/api/algo/plan", requestBody);
    }

    public Map<String, Object> adjustRoute(Object requestBody) {
        return postForMap("/api/algo/route/adjust", requestBody);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> postForMap(String uri, Object requestBody) {
        try {
            return restClient.post()
                    .uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientResponseException ex) {
            int code = ex.getStatusCode().value();
            String body = ex.getResponseBodyAsString();
            String detail = (body == null || body.isBlank()) ? ex.getMessage() : body;
            throw new BusinessException(code >= 400 && code < 500 ? code : 502,
                    "算法微服务返回异常 (" + code + "): " + detail);
        } catch (ResourceAccessException ex) {
            throw new BusinessException(503, "无法连接算法微服务，请确认 algo-service 已启动: " + ex.getMessage());
        }
    }

    public Map<String, Object> analyze(String mode, Object body) {
        return postForMap("/api/algo/demo/" + mode, body);
    }
}
