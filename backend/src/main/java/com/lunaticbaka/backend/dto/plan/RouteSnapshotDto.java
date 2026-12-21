package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class RouteSnapshotDto {
    @JsonProperty("vehicle_id")
    private String vehicleId;

    @JsonProperty("stop_sequence")
    private List<String> stopSequence = new ArrayList<>();
}
