package com.lunaticbaka.backend.dto.waybill;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignCourierRequest {
    @NotNull(message = "配送员不能为空")
    private Long courierId;
}
