package com.lunaticbaka.backend.entity;

import com.lunaticbaka.backend.datastructure.TrackingDoublyLinkedList;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 运单聚合根。物流轨迹直接使用课程实现的双向链表，JSON 中表现为普通数组。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Waybill {
    private Long id;
    private String waybillNo;
    private Long customerId;
    private Long merchantId;
    private Long courierId;
    private String productName;
    private String originStationId;
    private String originStationName;
    private String destinationStationId;
    private String destinationStationName;
    private String currentStationId;
    private String currentStationName;
    private WaybillStatus status;
    private Integer priority;
    private Double weight;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private TrackingDoublyLinkedList<TrackingEvent> trackingEvents = new TrackingDoublyLinkedList<>();

    /** 防止旧数据缺字段或显式 null 导致后续追加失败。 */
    public void ensureTrackingEvents() {
        if (trackingEvents == null) {
            trackingEvents = new TrackingDoublyLinkedList<>();
        }
    }

    /**
     * 深拷贝用于“先落盘、后替换内存”事务式提交，调用方无法绕过锁直接修改索引内对象。
     */
    public Waybill copy() {
        TrackingDoublyLinkedList<TrackingEvent> eventCopy = new TrackingDoublyLinkedList<>();
        if (trackingEvents != null) {
            for (TrackingEvent event : trackingEvents.toListForward()) {
                eventCopy.append(event.copy());
            }
        }
        return new Waybill(id, waybillNo, customerId, merchantId, courierId, productName,
                originStationId, originStationName, destinationStationId, destinationStationName,
                currentStationId, currentStationName, status, priority, weight, createdAt, updatedAt, eventCopy);
    }
}
