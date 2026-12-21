package com.lunaticbaka.backend.entity;

/**
 * 运单业务状态。
 *
 * <p>状态只由工作人员确认的业务事件推进，不能由预计时间或路径规划结果自动推断。
 */
public enum WaybillStatus {
    PENDING_SHIPMENT,
    IN_TRANSIT,
    ARRIVED,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED
}
