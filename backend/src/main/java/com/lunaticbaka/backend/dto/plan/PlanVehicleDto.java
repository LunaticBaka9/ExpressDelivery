package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class PlanVehicleDto {
    @JsonProperty("vehicle_id")
    private String vehicleId;

    @JsonProperty("max_load")
    private Double maxLoad = 100.0;

    @JsonProperty("speed_km_per_min")
    private Double speedKmPerMin = 0.5;
}
