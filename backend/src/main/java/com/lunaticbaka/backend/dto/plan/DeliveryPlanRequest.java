package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class DeliveryPlanRequest {
    @JsonProperty("center_no")
    private String centerNo;

    private List<PlanNodeDto> nodes = new ArrayList<>();
    private List<PlanEdgeDto> edges = new ArrayList<>();
    private List<PlanVehicleDto> vehicles = new ArrayList<>();
    private String algorithm = "GA";

    @JsonProperty("env_features")
    private EnvFeaturesDto envFeatures = new EnvFeaturesDto();

    @JsonProperty("enable_prediction")
    private Boolean enablePrediction = true;

    @JsonProperty("ga_generations")
    private Integer gaGenerations = 60;

    @JsonProperty("sa_iterations")
    private Integer saIterations = 200;
}
