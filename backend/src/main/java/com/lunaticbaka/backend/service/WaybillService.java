package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.auth.AuthSession;
import com.lunaticbaka.backend.dto.waybill.ArriveStationRequest;
import com.lunaticbaka.backend.dto.waybill.CreateWaybillRequest;
import com.lunaticbaka.backend.dto.waybill.WaybillOptionsDto;
import com.lunaticbaka.backend.entity.TrackingEvent;
import com.lunaticbaka.backend.entity.Waybill;

import java.util.List;
import java.util.Map;

public interface WaybillService {
    void initialize();

    List<Waybill> listMy(AuthSession session);

    Waybill getMy(AuthSession session, String waybillNo);

    List<TrackingEvent> getMyTracking(AuthSession session, String waybillNo);

    List<Waybill> listInternal(AuthSession session);

    Waybill getInternal(AuthSession session, String waybillNo);

    List<TrackingEvent> getInternalTracking(AuthSession session, String waybillNo, boolean ascending);

    Waybill create(AuthSession session, CreateWaybillRequest request);

    Waybill assign(AuthSession session, String waybillNo, Long courierId);

    Waybill ship(AuthSession session, String waybillNo);

    Waybill arrive(AuthSession session, String waybillNo, ArriveStationRequest request);

    Waybill outForDelivery(AuthSession session, String waybillNo);

    Waybill deliver(AuthSession session, String waybillNo);

    Waybill cancel(AuthSession session, String waybillNo);

    WaybillOptionsDto getOptions(AuthSession session);

    /** 管理员读取当前生产哈希索引的真实运行指标，不重建业务数据。 */
    Map<String, Object> inspectWaybillHashMetrics(AuthSession session);
}
