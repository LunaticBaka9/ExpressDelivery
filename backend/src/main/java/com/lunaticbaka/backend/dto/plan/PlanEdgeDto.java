package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class PlanEdgeDto {
    @JsonProperty("from_no")
    private String fromNo;

    @JsonProperty("to_no")
    private String toNo;

    private Double distance;

    @JsonProperty("base_time_min")
    private Double baseTimeMin;

    /** 通车状态：1-通车，0-封路/不可通行 */
    private Integer status = 1;

    /** 纯双向无向图，统一固定为 true */
    private Boolean bidirectional = true;

    /** 真实道路建模预留扩展位 */
    @JsonProperty("road_level")
    private String roadLevel = "NORMAL";

    @JsonProperty("traffic_factor")
    private Double trafficFactor = 1.0;

    private List<List<Double>> geometry;
}
