package com.lunaticbaka.backend.dto.waybill;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ArriveStationRequest {
    @NotBlank(message = "实际到站站点不能为空")
    private String stationId;

    @Size(max = 200, message = "到站说明不能超过 200 个字符")
    private String description;
}
