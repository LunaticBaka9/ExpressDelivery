package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.AuthContext;
import com.lunaticbaka.backend.auth.AuthSession;
import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.dto.waybill.ArriveStationRequest;
import com.lunaticbaka.backend.dto.waybill.AssignCourierRequest;
import com.lunaticbaka.backend.dto.waybill.CreateWaybillRequest;
import com.lunaticbaka.backend.dto.waybill.TrackingEventDto;
import com.lunaticbaka.backend.dto.waybill.WaybillDto;
import com.lunaticbaka.backend.dto.waybill.WaybillOptionsDto;
import com.lunaticbaka.backend.entity.TrackingEvent;
import com.lunaticbaka.backend.entity.Waybill;
import com.lunaticbaka.backend.service.WaybillService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 运单与物流追踪接口；所有身份均从 AuthContext 获取，禁止信任请求中的用户身份。 */
@RestController
@RequestMapping("/api/waybills")
@RequiredArgsConstructor
public class WaybillController {
    private final WaybillService waybillService;

    @GetMapping("/my")
    @RequireRoles(RoleConstants.CUSTOMER)
    public Result<List<WaybillDto>> myWaybills() {
        return Result.success(waybillService.listMy(session()).stream()
                .map(w -> toDto(w, false, List.of())).toList());
    }

    @GetMapping("/my/{waybillNo}")
    @RequireRoles(RoleConstants.CUSTOMER)
    public Result<WaybillDto> myWaybill(@PathVariable String waybillNo) {
        Waybill waybill = waybillService.getMy(session(), waybillNo);
        return Result.success(toDto(waybill, false, customerEvents(waybill)));
    }

    @GetMapping("/my/{waybillNo}/tracking")
    @RequireRoles(RoleConstants.CUSTOMER)
    public Result<List<TrackingEventDto>> myTracking(@PathVariable String waybillNo) {
        return Result.success(waybillService.getMyTracking(session(), waybillNo).stream()
                .map(e -> TrackingEventDto.from(e, false)).toList());
    }

    @GetMapping
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT, RoleConstants.COURIER})
    public Result<List<WaybillDto>> internalWaybills() {
        return Result.success(waybillService.listInternal(session()).stream()
                .map(w -> toDto(w, true, internalEvents(w, true))).toList());
    }

    @GetMapping("/options")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT, RoleConstants.COURIER})
    public Result<WaybillOptionsDto> options() {
        return Result.success(waybillService.getOptions(session()));
    }

    @GetMapping("/analysis/hash")
    @RequireRoles(RoleConstants.ADMIN)
    public Result<Map<String, Object>> hashAnalysis() {
        return Result.success(waybillService.inspectWaybillHashMetrics(session()));
    }

    @GetMapping("/{waybillNo}")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT, RoleConstants.COURIER})
    public Result<WaybillDto> internalWaybill(@PathVariable String waybillNo) {
        Waybill waybill = waybillService.getInternal(session(), waybillNo);
        return Result.success(toDto(waybill, true, internalEvents(waybill, true)));
    }

    @GetMapping("/{waybillNo}/tracking")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT, RoleConstants.COURIER})
    public Result<List<TrackingEventDto>> internalTracking(
            @PathVariable String waybillNo,
            @RequestParam(defaultValue = "asc") String order) {
        String normalized = order.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("asc") && !normalized.equals("desc")) {
            throw new BusinessException(400, "物流记录排序只支持 asc 或 desc");
        }
        return Result.success(waybillService.getInternalTracking(session(), waybillNo, normalized.equals("asc"))
                .stream().map(e -> TrackingEventDto.from(e, true)).toList());
    }

    @PostMapping
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<WaybillDto> create(@Valid @RequestBody CreateWaybillRequest request) {
        Waybill waybill = waybillService.create(session(), request);
        return Result.success("运单创建成功", toDto(waybill, true, internalEvents(waybill, true)));
    }

    @PostMapping("/{waybillNo}/assign")
    @RequireRoles(RoleConstants.ADMIN)
    public Result<WaybillDto> assign(@PathVariable String waybillNo,
                                     @Valid @RequestBody AssignCourierRequest request) {
        Waybill waybill = waybillService.assign(session(), waybillNo, request.getCourierId());
        return Result.success("配送员分配成功", toDto(waybill, true, internalEvents(waybill, true)));
    }

    @PostMapping("/{waybillNo}/ship")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<WaybillDto> ship(@PathVariable String waybillNo) {
        Waybill waybill = waybillService.ship(session(), waybillNo);
        return Result.success("已确认发货", toDto(waybill, true, internalEvents(waybill, true)));
    }

    @PostMapping("/{waybillNo}/arrive")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.COURIER})
    public Result<WaybillDto> arrive(@PathVariable String waybillNo,
                                     @Valid @RequestBody ArriveStationRequest request) {
        Waybill waybill = waybillService.arrive(session(), waybillNo, request);
        return Result.success("到站登记成功", toDto(waybill, true, internalEvents(waybill, true)));
    }

    @PostMapping("/{waybillNo}/out-for-delivery")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.COURIER})
    public Result<WaybillDto> outForDelivery(@PathVariable String waybillNo) {
        Waybill waybill = waybillService.outForDelivery(session(), waybillNo);
        return Result.success("已开始派送", toDto(waybill, true, internalEvents(waybill, true)));
    }

    @PostMapping("/{waybillNo}/deliver")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.COURIER})
    public Result<WaybillDto> deliver(@PathVariable String waybillNo) {
        Waybill waybill = waybillService.deliver(session(), waybillNo);
        return Result.success("已确认签收", toDto(waybill, true, internalEvents(waybill, true)));
    }

    @PostMapping("/{waybillNo}/cancel")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<WaybillDto> cancel(@PathVariable String waybillNo) {
        Waybill waybill = waybillService.cancel(session(), waybillNo);
        return Result.success("运单已取消", toDto(waybill, true, internalEvents(waybill, true)));
    }

    private AuthSession session() {
        AuthSession session = AuthContext.get();
        if (session == null) {
            throw new BusinessException(401, "未登录或会话已过期");
        }
        return session;
    }

    private static WaybillDto toDto(Waybill waybill, boolean internal, List<TrackingEventDto> events) {
        return WaybillDto.from(waybill, internal, events);
    }

    private static List<TrackingEventDto> customerEvents(Waybill waybill) {
        return waybill.getTrackingEvents().toListBackward().stream()
                .map(e -> TrackingEventDto.from(e, false)).toList();
    }

    private static List<TrackingEventDto> internalEvents(Waybill waybill, boolean ascending) {
        List<TrackingEvent> events = ascending ? waybill.getTrackingEvents().toListForward()
                : waybill.getTrackingEvents().toListBackward();
        return events.stream().map(e -> TrackingEventDto.from(e, true)).toList();
    }
}
