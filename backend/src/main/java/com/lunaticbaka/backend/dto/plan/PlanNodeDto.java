package com.lunaticbaka.backend.dto.plan;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

@Data
public class PlanNodeDto {
    @JsonProperty("site_no")
    private String siteNo;

    @JsonProperty("site_name")
    private String siteName;

    @JsonProperty("site_type")
    private String siteType = "DELIVERY_POINT";

    @JsonProperty("coord_x")
    private Double coordX = 0.0;

    @JsonProperty("coord_y")
    private Double coordY = 0.0;

    /** 真实地图经度/纬度/坐标系（预留扩展位） */
    private Double longitude;
    private Double latitude;

    @JsonProperty("coord_type")
    private String coordType = "SIMULATED";

    /** 非负整数需求件数；缺省按 1 兼容旧请求，显式 0 表示仅作为路网站点。 */
    private Integer demand = 1;
    private Double weight = 0.0;
    private Integer priority = 1;

    @JsonProperty("earliest_minute")
    private Integer earliestMinute = 0;

    @JsonProperty("latest_minute")
    private Integer latestMinute = 1440;

    @JsonProperty("service_min")
    private Double serviceMin = 10.0;

    private Map<String, Object> extra;
}
