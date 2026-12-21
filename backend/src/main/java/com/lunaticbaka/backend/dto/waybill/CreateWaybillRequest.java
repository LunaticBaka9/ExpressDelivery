package com.lunaticbaka.backend.dto.waybill;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 创建运单请求；商家账号的 merchantId 最终由后端会话绑定覆盖并校验。 */
@Data
public class CreateWaybillRequest {
    @NotBlank(message = "运单号不能为空")
    @Size(max = 40, message = "运单号不能超过 40 个字符")
    private String waybillNo;

    @NotNull(message = "收件用户不能为空")
    private Long customerId;

    /** 管理员创建时必填；商家创建时留空或必须等于本人显式绑定商家。 */
    private Long merchantId;

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 128, message = "商品名称不能超过 128 个字符")
    private String productName;

    @NotBlank(message = "发货站点不能为空")
    private String originStationId;

    @NotBlank(message = "目的站点不能为空")
    private String destinationStationId;

    @Min(value = 1, message = "优先级必须在 1~3 之间")
    @Max(value = 3, message = "优先级必须在 1~3 之间")
    private Integer priority = 1;

    @NotNull(message = "货物重量不能为空")
    @Positive(message = "货物重量必须大于 0")
    private Double weight;
}
