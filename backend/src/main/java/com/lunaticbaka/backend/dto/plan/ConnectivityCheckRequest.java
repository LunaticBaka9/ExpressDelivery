package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ConnectivityCheckRequest {
    private List<PlanNodeDto> nodes = new ArrayList<>();
    private List<PlanEdgeDto> edges = new ArrayList<>();

    @JsonProperty("center_no")
    private String centerNo;

    private String traversal = "bfs";
}
