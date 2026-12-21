package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class RouteStopNodeDto {
    @JsonProperty("order_index")
    private Integer orderIndex;

    @JsonProperty("site_no")
    private String siteNo;

    @JsonProperty("site_name")
    private String siteName;

    @JsonProperty("site_type")
    private String siteType = "DELIVERY_POINT";

    @JsonProperty("prev_site_no")
    private String prevSiteNo;

    @JsonProperty("next_site_no")
    private String nextSiteNo;

    private Double weight = 0.0;
    private Integer priority = 1;

    @JsonProperty("leg_distance")
    private Double legDistance = 0.0;

    @JsonProperty("leg_time_min")
    private Double legTimeMin = 0.0;

    @JsonProperty("cumulative_distance")
    private Double cumulativeDistance = 0.0;

    @JsonProperty("cumulative_load")
    private Double cumulativeLoad = 0.0;

    @JsonProperty("arrival_time_min")
    private Double arrivalTimeMin = 0.0;

    @JsonProperty("departure_time_min")
    private Double departureTimeMin = 0.0;

    @JsonProperty("leg_path")
    private List<String> legPath = new ArrayList<>();
}
