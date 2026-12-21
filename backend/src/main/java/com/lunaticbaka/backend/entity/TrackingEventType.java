package com.lunaticbaka.backend.entity;

/** 物流轨迹事件类型；到站的站名以事件发生时的快照为准。 */
public enum TrackingEventType {
    CREATED,
    ASSIGNED,
    SHIPPED,
    ARRIVED,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED
}
