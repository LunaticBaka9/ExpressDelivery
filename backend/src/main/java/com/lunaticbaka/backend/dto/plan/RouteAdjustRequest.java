package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class RouteAdjustRequest {
    @JsonProperty("center_no")
    @JsonAlias("centerNo")
    private String centerNo;

    private List<PlanNodeDto> nodes = new ArrayList<>();
    private List<PlanEdgeDto> edges = new ArrayList<>();

    @JsonProperty("max_capacity")
    @JsonAlias("maxCapacity")
    private Double maxCapacity;

    @JsonProperty("vehicle_speed")
    @JsonAlias("vehicleSpeed")
    private Double vehicleSpeed;

    private List<PlanVehicleDto> vehicles;
    private List<RouteSnapshotDto> routes = new ArrayList<>();

    @JsonProperty("target_vehicle_id")
    @JsonAlias("targetVehicleId")
    private String targetVehicleId;

    /** INSERT_AFTER / INSERT_BEFORE / REMOVE / MOVE_UP / MOVE_DOWN / SWAP */
    private String operation;

    @JsonProperty("site_no")
    @JsonAlias("siteNo")
    private String siteNo;

    @JsonProperty("anchor_site_no")
    @JsonAlias("anchorSiteNo")
    private String anchorSiteNo;

    @JsonProperty("env_features")
    @JsonAlias("envFeatures")
    private EnvFeaturesDto envFeatures = new EnvFeaturesDto();

    @JsonProperty("enable_prediction")
    @JsonAlias("enablePrediction")
    private Boolean enablePrediction = true;

    private String algorithm = "GA";
}
