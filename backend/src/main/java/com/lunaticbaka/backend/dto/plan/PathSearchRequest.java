package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class PathSearchRequest {
    private List<PlanNodeDto> nodes = new ArrayList<>();
    private List<PlanEdgeDto> edges = new ArrayList<>();

    @JsonProperty("start_no")
    private String startNo;

    @JsonProperty("end_no")
    private String endNo;

    private String algorithm = "dijkstra";
}
