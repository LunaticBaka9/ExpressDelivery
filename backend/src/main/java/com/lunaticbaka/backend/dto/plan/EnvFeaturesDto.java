package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class EnvFeaturesDto {
    @JsonProperty("hour_of_day")
    private Integer hourOfDay = 10;

    private String weather = "SUNNY";

    @JsonProperty("is_weekend")
    private Boolean isWeekend = false;
}
