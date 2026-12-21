package com.lunaticbaka.backend.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 一条由操作人员确认的物流事件。
 * stationName 是历史快照，后续修改站点资料不会改写历史轨迹。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrackingEvent {
    private Long id;
    private TrackingEventType eventType;
    private String stationId;
    private String stationName;
    private String description;
    private Long operatorId;
    private LocalDateTime createdAt;

    public TrackingEvent copy() {
        return new TrackingEvent(id, eventType, stationId, stationName, description, operatorId, createdAt);
    }
}
