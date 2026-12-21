package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.entity.Waybill;
import com.lunaticbaka.backend.entity.WaybillStatus;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 只读校验独立演示目录，确认夹具可被正式 JSON 反序列化路径加载。 */
class WaybillDemoFixtureTest {
    @Test
    void demoFixtureContainsAllStatusesAndRebuildsTrackingChains() {
        JsonFileStorageService storage = new JsonFileStorageService("data/demo");
        List<Waybill> waybills = storage.loadWaybills();
        assertEquals(12, waybills.size());
        assertEquals(EnumSet.allOf(WaybillStatus.class), waybills.stream().map(Waybill::getStatus)
                .collect(() -> EnumSet.noneOf(WaybillStatus.class), EnumSet::add, EnumSet::addAll));
        assertEquals(2, waybills.stream().map(Waybill::getCustomerId).distinct().count());
        assertEquals(2, waybills.stream().map(Waybill::getCourierId).filter(java.util.Objects::nonNull).distinct().count());
        assertTrue(waybills.stream().allMatch(w -> w.getTrackingEvents().size() > 0));
        assertEquals(7, storage.loadUsers().size());
        assertTrue(storage.loadUsers().stream().filter(u -> "MERCHANT".equals(u.getRole()))
                .allMatch(u -> u.getMerchantId() != null));
    }
}
