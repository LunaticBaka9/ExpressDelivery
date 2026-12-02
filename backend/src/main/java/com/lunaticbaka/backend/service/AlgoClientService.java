package com.lunaticbaka.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class AlgoClientService {

    private final RestClient restClient;

    public AlgoClientService(@Value("${algo.service.base-url:http://localhost:8000}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> searchPath(Map<String, Object> requestBody) {
        return restClient.post()
                .uri("/api/algo/search")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(Map.class);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> runPlan(Map<String, Object> requestBody) {
        return restClient.post()
                .uri("/api/algo/plan")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(Map.class);
    }
}
