package com.lunaticbaka.backend.dto.waybill;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.lunaticbaka.backend.entity.Waybill;
import com.lunaticbaka.backend.entity.WaybillStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 运单响应。customer 视图明确清除用户、商家、配送员及操作人等内部字段。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WaybillDto(
        Long id,
        String waybillNo,
        Long customerId,
        Long merchantId,
        Long courierId,
        String productName,
        String originStationId,
        String originStationName,
        String destinationStationId,
        String destinationStationName,
        String currentStationId,
        String currentStationName,
        WaybillStatus status,
        Integer priority,
        Double weight,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<TrackingEventDto> trackingEvents
) {
    public static WaybillDto from(Waybill waybill, boolean internal, List<TrackingEventDto> events) {
        return new WaybillDto(waybill.getId(), waybill.getWaybillNo(),
                internal ? waybill.getCustomerId() : null,
                internal ? waybill.getMerchantId() : null,
                internal ? waybill.getCourierId() : null,
                waybill.getProductName(), waybill.getOriginStationId(), waybill.getOriginStationName(),
                waybill.getDestinationStationId(), waybill.getDestinationStationName(),
                waybill.getCurrentStationId(), waybill.getCurrentStationName(), waybill.getStatus(),
                waybill.getPriority(), waybill.getWeight(), waybill.getCreatedAt(), waybill.getUpdatedAt(), events);
    }
}
