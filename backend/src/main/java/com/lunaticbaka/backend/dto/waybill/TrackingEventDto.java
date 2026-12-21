package com.lunaticbaka.backend.dto.waybill;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.lunaticbaka.backend.entity.TrackingEvent;
import com.lunaticbaka.backend.entity.TrackingEventType;

import java.time.LocalDateTime;

/** 普通用户视图不携带 operatorId，避免暴露内部操作人资料。 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TrackingEventDto(
        Long id,
        TrackingEventType eventType,
        String stationId,
        String stationName,
        String description,
        Long operatorId,
        LocalDateTime createdAt
) {
    public static TrackingEventDto from(TrackingEvent event, boolean internal) {
        return new TrackingEventDto(event.getId(), event.getEventType(), event.getStationId(),
                event.getStationName(), event.getDescription(), internal ? event.getOperatorId() : null,
                event.getCreatedAt());
    }
}
