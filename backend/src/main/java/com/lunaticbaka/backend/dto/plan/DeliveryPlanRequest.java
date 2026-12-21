package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class DeliveryPlanRequest {
    @JsonProperty("center_no")
    @JsonAlias("centerNo")
    private String centerNo;

    private List<PlanNodeDto> nodes = new ArrayList<>();
    private List<PlanEdgeDto> edges = new ArrayList<>();

    /** 统一运力参数：单车默认最大载重（kg） */
    @JsonProperty("max_capacity")
    @JsonAlias("maxCapacity")
    private Double maxCapacity;

    /** 统一运力参数：平均行驶速度（km/min） */
    @JsonProperty("vehicle_speed")
    @JsonAlias("vehicleSpeed")
    private Double vehicleSpeed;

    /** 向下兼容字段：若未提供统一参数时可回退读取 */
    private List<PlanVehicleDto> vehicles;

    private String algorithm = "GA";

    @JsonProperty("env_features")
    @JsonAlias("envFeatures")
    private EnvFeaturesDto envFeatures = new EnvFeaturesDto();

    @JsonProperty("enable_prediction")
    @JsonAlias("enablePrediction")
    private Boolean enablePrediction = true;

    @JsonProperty("ga_generations")
    @JsonAlias("gaGenerations")
    private Integer gaGenerations = 60;

    @JsonProperty("sa_iterations")
    @JsonAlias("saIterations")
    private Integer saIterations = 200;
}
