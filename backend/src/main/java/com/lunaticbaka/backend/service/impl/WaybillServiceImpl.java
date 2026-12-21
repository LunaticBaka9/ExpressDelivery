package com.lunaticbaka.backend.service.impl;

import com.lunaticbaka.backend.auth.AuthSession;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.datastructure.WaybillHashTable;
import com.lunaticbaka.backend.dto.waybill.ArriveStationRequest;
import com.lunaticbaka.backend.dto.waybill.CreateWaybillRequest;
import com.lunaticbaka.backend.dto.waybill.WaybillOptionsDto;
import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.TrackingEvent;
import com.lunaticbaka.backend.entity.TrackingEventType;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.entity.Waybill;
import com.lunaticbaka.backend.entity.WaybillStatus;
import com.lunaticbaka.backend.service.DistributionCenterService;
import com.lunaticbaka.backend.service.MerchantService;
import com.lunaticbaka.backend.service.UserService;
import com.lunaticbaka.backend.service.WaybillService;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * 运单业务服务。
 *
 * <p>一致性策略：所有写操作先在同一把公平写锁内完成权限、归属和状态校验，
 * 再在运单深拷贝上追加链表事件并整体写 JSON，只有文件保存成功才替换哈希索引中的对象。
 * 因此保存异常不会把未落盘的修改暴露给后续请求，并发写也不会互相覆盖物流事件。
 * 读锁只用于保护桶数组和链表遍历，返回值仍是深拷贝，避免控制器或测试直接改内部状态。
 */
@Service
public class WaybillServiceImpl implements WaybillService {
    private final JsonFileStorageService fileStorageService;
    private final UserService userService;
    private final DistributionCenterService centerService;
    private final MerchantService merchantService;

    /** 生产查询索引，不在每次请求重建；Key 统一为去空格并转大写的运单号。 */
    private final WaybillHashTable<Waybill> waybillIndex = new WaybillHashTable<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock(true);
    private long nextWaybillId = 1L;
    private long nextEventId = 1L;

    public WaybillServiceImpl(JsonFileStorageService fileStorageService,
                              UserService userService,
                              DistributionCenterService centerService,
                              MerchantService merchantService) {
        this.fileStorageService = fileStorageService;
        this.userService = userService;
        this.centerService = centerService;
        this.merchantService = merchantService;
    }

    /** 启动时恢复索引；重复运单号、空文件和损坏 JSON 都会阻止静默启动为空数据。 */
    @PostConstruct
    @Override
    public void initialize() {
        lock.writeLock().lock();
        try {
            List<Waybill> loaded = fileStorageService.loadWaybills();
            waybillIndex.clear();
            nextWaybillId = 1L;
            nextEventId = 1L;
            for (Waybill waybill : loaded) {
                if (waybill == null) {
                    throw new BusinessException(500, "运单文件包含空记录，已停止加载");
                }
                String no = normalizeWaybillNo(waybill.getWaybillNo());
                if (waybillIndex.containsKey(no)) {
                    throw new BusinessException(500, "运单号重复，无法恢复索引: " + no);
                }
                if (waybill.getStatus() == null) {
                    throw new BusinessException(500, "运单缺少状态，无法恢复: " + no);
                }
                waybill.setWaybillNo(no);
                waybill.ensureTrackingEvents();
                if (waybill.getId() == null) {
                    waybill.setId(nextWaybillId);
                }
                nextWaybillId = Math.max(nextWaybillId, waybill.getId() + 1);
                for (TrackingEvent event : waybill.getTrackingEvents().toListForward()) {
                    if (event == null || event.getId() == null) {
                        throw new BusinessException(500, "运单 " + no + " 包含无 ID 的物流事件");
                    }
                    nextEventId = Math.max(nextEventId, event.getId() + 1);
                }
                waybillIndex.put(no, waybill);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<Waybill> listMy(AuthSession session) {
        requireRole(session, RoleConstants.CUSTOMER);
        lock.readLock().lock();
        try {
            return waybillIndex.values().stream()
                    .filter(w -> Objects.equals(w.getCustomerId(), session.userId()))
                    .map(Waybill::copy)
                    .sorted(newestFirst())
                    .toList();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Waybill getMy(AuthSession session, String waybillNo) {
        requireRole(session, RoleConstants.CUSTOMER);
        lock.readLock().lock();
        try {
            Waybill waybill = findByNo(waybillNo);
            // 对非本人运单统一返回 404，避免通过错误差异探测他人的运单号。
            if (waybill == null || !Objects.equals(waybill.getCustomerId(), session.userId())) {
                throw new BusinessException(404, "运单不存在或不属于当前用户");
            }
            return waybill.copy();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<TrackingEvent> getMyTracking(AuthSession session, String waybillNo) {
        Waybill waybill = getMy(session, waybillNo);
        return copyEvents(waybill.getTrackingEvents().toListBackward());
    }

    @Override
    public List<Waybill> listInternal(AuthSession session) {
        requireStaff(session);
        lock.readLock().lock();
        try {
            Long merchantId = isRole(session, RoleConstants.MERCHANT) ? currentMerchantId(session) : null;
            return waybillIndex.values().stream()
                    .filter(w -> canReadInternal(session, w, merchantId))
                    .map(Waybill::copy)
                    .sorted(newestFirst())
                    .toList();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Waybill getInternal(AuthSession session, String waybillNo) {
        requireStaff(session);
        lock.readLock().lock();
        try {
            Waybill waybill = findByNo(waybillNo);
            if (waybill == null) {
                throw new BusinessException(404, "运单不存在");
            }
            assertInternalOwnership(session, waybill);
            return waybill.copy();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<TrackingEvent> getInternalTracking(AuthSession session, String waybillNo, boolean ascending) {
        Waybill waybill = getInternal(session, waybillNo);
        List<TrackingEvent> events = ascending
                ? waybill.getTrackingEvents().toListForward()
                : waybill.getTrackingEvents().toListBackward();
        return copyEvents(events);
    }

    @Override
    public Waybill create(AuthSession session, CreateWaybillRequest request) {
        requireRole(session, RoleConstants.ADMIN, RoleConstants.MERCHANT);
        if (request == null) {
            throw new BusinessException(400, "创建运单请求不能为空");
        }
        lock.writeLock().lock();
        try {
            String no = normalizeWaybillNo(request.getWaybillNo());
            if (waybillIndex.containsKey(no)) {
                throw new BusinessException(409, "运单号已存在: " + no);
            }
            User customer = requireCustomer(request.getCustomerId());
            Long merchantId = resolveMerchantForCreate(session, request.getMerchantId());
            WaybillOptionsDto.StationDto origin = resolveStation(request.getOriginStationId());
            WaybillOptionsDto.StationDto destination = resolveStation(request.getDestinationStationId());
            if (origin.id().equals(destination.id())) {
                throw new BusinessException(400, "发货站点与目的站点不能相同");
            }

            LocalDateTime now = LocalDateTime.now();
            Waybill candidate = new Waybill();
            candidate.setId(nextWaybillId);
            candidate.setWaybillNo(no);
            candidate.setCustomerId(customer.getId());
            candidate.setMerchantId(merchantId);
            candidate.setProductName(request.getProductName().trim());
            candidate.setOriginStationId(origin.id());
            candidate.setOriginStationName(origin.name());
            candidate.setDestinationStationId(destination.id());
            candidate.setDestinationStationName(destination.name());
            candidate.setCurrentStationId(origin.id());
            candidate.setCurrentStationName(origin.name());
            candidate.setStatus(WaybillStatus.PENDING_SHIPMENT);
            candidate.setPriority(request.getPriority() == null ? 1 : request.getPriority());
            candidate.setWeight(request.getWeight());
            candidate.setCreatedAt(now);
            candidate.setUpdatedAt(now);
            candidate.ensureTrackingEvents();
            candidate.getTrackingEvents().append(new TrackingEvent(nextEventId, TrackingEventType.CREATED,
                    origin.id(), origin.name(), "运单已创建，等待发货", session.userId(), now));
            persistCreate(candidate);
            return candidate.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Waybill assign(AuthSession session, String waybillNo, Long courierId) {
        requireRole(session, RoleConstants.ADMIN);
        if (courierId == null) {
            throw new BusinessException(400, "配送员不能为空");
        }
        lock.writeLock().lock();
        try {
            Waybill original = requireIndexed(waybillNo);
            WaybillStatus status = original.getStatus();
            if (status == WaybillStatus.OUT_FOR_DELIVERY || status == WaybillStatus.DELIVERED
                    || status == WaybillStatus.CANCELLED) {
                throw new BusinessException(409, "当前状态不允许重新分配配送员");
            }
            User courier = userService.getById(courierId);
            if (courier == null || !RoleConstants.COURIER.equalsIgnoreCase(courier.getRole())) {
                throw new BusinessException(400, "分配的账号不是有效配送员");
            }
            if (courier.getStatus() != null && courier.getStatus() == 0) {
                throw new BusinessException(400, "不能分配已禁用的配送员");
            }
            if (Objects.equals(original.getCourierId(), courierId)) {
                return original.copy();
            }
            Waybill candidate = original.copy();
            candidate.setCourierId(courierId);
            LocalDateTime now = LocalDateTime.now();
            candidate.getTrackingEvents().append(new TrackingEvent(nextEventId, TrackingEventType.ASSIGNED,
                    candidate.getCurrentStationId(), candidate.getCurrentStationName(),
                    "已分配给配送员账号 #" + courierId, session.userId(), now));
            candidate.setUpdatedAt(now);
            persistReplace(candidate);
            return candidate.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Waybill ship(AuthSession session, String waybillNo) {
        requireRole(session, RoleConstants.ADMIN, RoleConstants.MERCHANT);
        lock.writeLock().lock();
        try {
            Waybill original = requireIndexed(waybillNo);
            assertMerchantOwnershipIfNeeded(session, original);
            if (original.getStatus() == WaybillStatus.IN_TRANSIT
                    && lastEvent(original) != null
                    && lastEvent(original).getEventType() == TrackingEventType.SHIPPED) {
                return original.copy();
            }
            requireStatus(original, WaybillStatus.PENDING_SHIPMENT, "只有待发货运单可以确认发货");
            Waybill candidate = original.copy();
            LocalDateTime now = LocalDateTime.now();
            candidate.setStatus(WaybillStatus.IN_TRANSIT);
            candidate.setCurrentStationId(candidate.getOriginStationId());
            candidate.setCurrentStationName(candidate.getOriginStationName());
            candidate.getTrackingEvents().append(new TrackingEvent(nextEventId, TrackingEventType.SHIPPED,
                    candidate.getOriginStationId(), candidate.getOriginStationName(),
                    "商家已确认发货", session.userId(), now));
            candidate.setUpdatedAt(now);
            persistReplace(candidate);
            return candidate.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Waybill arrive(AuthSession session, String waybillNo, ArriveStationRequest request) {
        requireRole(session, RoleConstants.ADMIN, RoleConstants.COURIER);
        if (request == null) {
            throw new BusinessException(400, "到站请求不能为空");
        }
        lock.writeLock().lock();
        try {
            Waybill original = requireIndexed(waybillNo);
            assertCourierOwnershipIfNeeded(session, original);
            WaybillOptionsDto.StationDto station = resolveStation(request.getStationId());
            TrackingEvent last = lastEvent(original);
            // 网络重试造成的同一笔到站重复提交直接返回已保存结果，不追加链表节点。
            if (last != null && last.getEventType() == TrackingEventType.ARRIVED
                    && Objects.equals(last.getStationId(), station.id())
                    && (original.getStatus() == WaybillStatus.IN_TRANSIT
                    || original.getStatus() == WaybillStatus.ARRIVED)) {
                return original.copy();
            }
            requireStatus(original, WaybillStatus.IN_TRANSIT, "只有运输中的运单可以登记到站");
            Waybill candidate = original.copy();
            LocalDateTime now = LocalDateTime.now();
            boolean atDestination = station.id().equals(candidate.getDestinationStationId());
            candidate.setStatus(atDestination ? WaybillStatus.ARRIVED : WaybillStatus.IN_TRANSIT);
            candidate.setCurrentStationId(station.id());
            candidate.setCurrentStationName(station.name());
            String description = request.getDescription() == null || request.getDescription().isBlank()
                    ? (atDestination ? "已确认到达目的站点" : "已确认到达中转站点")
                    : request.getDescription().trim();
            candidate.getTrackingEvents().append(new TrackingEvent(nextEventId, TrackingEventType.ARRIVED,
                    station.id(), station.name(), description, session.userId(), now));
            candidate.setUpdatedAt(now);
            persistReplace(candidate);
            return candidate.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Waybill outForDelivery(AuthSession session, String waybillNo) {
        requireRole(session, RoleConstants.ADMIN, RoleConstants.COURIER);
        lock.writeLock().lock();
        try {
            Waybill original = requireIndexed(waybillNo);
            assertCourierOwnershipIfNeeded(session, original);
            if (original.getStatus() == WaybillStatus.OUT_FOR_DELIVERY) {
                return original.copy();
            }
            requireStatus(original, WaybillStatus.ARRIVED, "只有已到目的站的运单可以开始派送");
            if (original.getCourierId() == null) {
                throw new BusinessException(409, "开始派送前必须分配配送员");
            }
            Waybill candidate = original.copy();
            LocalDateTime now = LocalDateTime.now();
            candidate.setStatus(WaybillStatus.OUT_FOR_DELIVERY);
            candidate.getTrackingEvents().append(new TrackingEvent(nextEventId,
                    TrackingEventType.OUT_FOR_DELIVERY, candidate.getCurrentStationId(),
                    candidate.getCurrentStationName(), "配送员已开始派送", session.userId(), now));
            candidate.setUpdatedAt(now);
            persistReplace(candidate);
            return candidate.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Waybill deliver(AuthSession session, String waybillNo) {
        requireRole(session, RoleConstants.ADMIN, RoleConstants.COURIER);
        lock.writeLock().lock();
        try {
            Waybill original = requireIndexed(waybillNo);
            assertCourierOwnershipIfNeeded(session, original);
            if (original.getStatus() == WaybillStatus.DELIVERED) {
                return original.copy();
            }
            requireStatus(original, WaybillStatus.OUT_FOR_DELIVERY, "只有派送中的运单可以确认签收");
            Waybill candidate = original.copy();
            LocalDateTime now = LocalDateTime.now();
            candidate.setStatus(WaybillStatus.DELIVERED);
            candidate.getTrackingEvents().append(new TrackingEvent(nextEventId, TrackingEventType.DELIVERED,
                    candidate.getDestinationStationId(), candidate.getDestinationStationName(),
                    "收件人已确认签收", session.userId(), now));
            candidate.setUpdatedAt(now);
            persistReplace(candidate);
            return candidate.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Waybill cancel(AuthSession session, String waybillNo) {
        requireRole(session, RoleConstants.ADMIN, RoleConstants.MERCHANT);
        lock.writeLock().lock();
        try {
            Waybill original = requireIndexed(waybillNo);
            assertMerchantOwnershipIfNeeded(session, original);
            if (original.getStatus() == WaybillStatus.CANCELLED) {
                return original.copy();
            }
            requireStatus(original, WaybillStatus.PENDING_SHIPMENT, "只有待发货运单可以取消");
            Waybill candidate = original.copy();
            LocalDateTime now = LocalDateTime.now();
            candidate.setStatus(WaybillStatus.CANCELLED);
            candidate.getTrackingEvents().append(new TrackingEvent(nextEventId, TrackingEventType.CANCELLED,
                    candidate.getCurrentStationId(), candidate.getCurrentStationName(),
                    "运单已取消", session.userId(), now));
            candidate.setUpdatedAt(now);
            persistReplace(candidate);
            return candidate.copy();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public WaybillOptionsDto getOptions(AuthSession session) {
        requireStaff(session);
        List<WaybillOptionsDto.StationDto> stations = buildStations();
        List<WaybillOptionsDto.UserOptionDto> customers = new ArrayList<>();
        List<WaybillOptionsDto.UserOptionDto> couriers = new ArrayList<>();
        List<WaybillOptionsDto.MerchantOptionDto> merchants = new ArrayList<>();
        if (!isRole(session, RoleConstants.COURIER)) {
            customers = userService.listByRole(RoleConstants.CUSTOMER).stream()
                    .map(u -> new WaybillOptionsDto.UserOptionDto(u.getId(), u.getUsername(), null))
                    .toList();
        }
        if (isRole(session, RoleConstants.ADMIN)) {
            couriers = userService.listByRole(RoleConstants.COURIER).stream()
                    .filter(u -> u.getStatus() == null || u.getStatus() != 0)
                    .map(u -> new WaybillOptionsDto.UserOptionDto(u.getId(), u.getUsername(), null))
                    .toList();
            merchants = merchantService.list().stream()
                    .map(m -> new WaybillOptionsDto.MerchantOptionDto(m.getId(), m.getName()))
                    .toList();
        }
        return new WaybillOptionsDto(stations, customers, couriers, merchants);
    }

    @Override
    public Map<String, Object> inspectWaybillHashMetrics(AuthSession session) {
        requireRole(session, RoleConstants.ADMIN);
        lock.readLock().lock();
        try {
            // 直接读取正在服务运单查询的哈希表，而非为可视化另建统计副本。
            return waybillIndex.inspectMetrics();
        } finally {
            lock.readLock().unlock();
        }
    }

    private void persistCreate(Waybill candidate) {
        List<Waybill> snapshot = persistenceSnapshot(candidate);
        fileStorageService.saveWaybills(snapshot);
        waybillIndex.put(candidate.getWaybillNo(), candidate);
        advanceCounters(candidate);
    }

    private void persistReplace(Waybill candidate) {
        List<Waybill> snapshot = persistenceSnapshot(candidate);
        fileStorageService.saveWaybills(snapshot);
        waybillIndex.put(candidate.getWaybillNo(), candidate);
        advanceCounters(candidate);
    }

    /** 整体 JSON 重写为 O(N+E)，但与内存链表的 O(1) 追加是两种不同复杂度。 */
    private List<Waybill> persistenceSnapshot(Waybill changed) {
        List<Waybill> result = new ArrayList<>();
        boolean replaced = false;
        for (Waybill existing : waybillIndex.values()) {
            if (existing.getWaybillNo().equals(changed.getWaybillNo())) {
                result.add(changed.copy());
                replaced = true;
            } else {
                result.add(existing.copy());
            }
        }
        if (!replaced) {
            result.add(changed.copy());
        }
        result.sort(Comparator.comparing(Waybill::getId, Comparator.nullsLast(Long::compareTo)));
        return result;
    }

    private void advanceCounters(Waybill candidate) {
        nextWaybillId = Math.max(nextWaybillId, candidate.getId() + 1);
        for (TrackingEvent event : candidate.getTrackingEvents().toListForward()) {
            nextEventId = Math.max(nextEventId, event.getId() + 1);
        }
    }

    private List<WaybillOptionsDto.StationDto> buildStations() {
        List<WaybillOptionsDto.StationDto> stations = new ArrayList<>();
        for (DistributionCenter center : centerService.list()) {
            stations.add(new WaybillOptionsDto.StationDto("CENTER:" + center.getId(), center.getName(),
                    "CENTER", center.getId()));
        }
        for (Merchant merchant : merchantService.list()) {
            stations.add(new WaybillOptionsDto.StationDto("MERCHANT:" + merchant.getId(), merchant.getName(),
                    "DELIVERY_POINT", merchant.getId()));
        }
        return stations;
    }

    private WaybillOptionsDto.StationDto resolveStation(String rawId) {
        String id = rawId == null ? "" : rawId.trim().toUpperCase(Locale.ROOT);
        if (id.isBlank()) {
            throw new BusinessException(400, "站点不能为空");
        }
        return buildStations().stream().filter(s -> s.id().equals(id)).findFirst()
                .orElseThrow(() -> new BusinessException(400, "站点不存在: " + id));
    }

    private Long resolveMerchantForCreate(AuthSession session, Long requestedMerchantId) {
        if (isRole(session, RoleConstants.MERCHANT)) {
            Long bound = currentMerchantId(session);
            if (requestedMerchantId != null && !requestedMerchantId.equals(bound)) {
                throw new BusinessException(403, "商家只能创建属于自己商家的运单");
            }
            return bound;
        }
        if (requestedMerchantId == null || merchantService.getById(requestedMerchantId) == null) {
            throw new BusinessException(400, "管理员创建运单时必须选择存在的商家");
        }
        return requestedMerchantId;
    }

    private Long currentMerchantId(AuthSession session) {
        User account = userService.getById(session.userId());
        if (account == null) {
            throw new BusinessException(401, "当前账号不存在");
        }
        if (!RoleConstants.MERCHANT.equalsIgnoreCase(account.getRole()) || account.getMerchantId() == null
                || merchantService.getById(account.getMerchantId()) == null) {
            throw new BusinessException(403, "当前商家账号尚未由管理员显式关联商家");
        }
        return account.getMerchantId();
    }

    private User requireCustomer(Long customerId) {
        User customer = customerId == null ? null : userService.getById(customerId);
        if (customer == null || (customer.getRole() != null
                && !RoleConstants.CUSTOMER.equalsIgnoreCase(customer.getRole()))) {
            throw new BusinessException(400, "收件用户不存在或不是普通用户");
        }
        if (customer.getStatus() != null && customer.getStatus() == 0) {
            throw new BusinessException(400, "不能为已禁用用户创建运单");
        }
        return customer;
    }

    private void assertInternalOwnership(AuthSession session, Waybill waybill) {
        if (isRole(session, RoleConstants.ADMIN)) {
            return;
        }
        if (isRole(session, RoleConstants.MERCHANT)) {
            if (!Objects.equals(waybill.getMerchantId(), currentMerchantId(session))) {
                throw new BusinessException(404, "运单不存在或不属于当前商家");
            }
            return;
        }
        if (isRole(session, RoleConstants.COURIER)
                && Objects.equals(waybill.getCourierId(), session.userId())) {
            return;
        }
        throw new BusinessException(404, "运单不存在或未分配给当前配送员");
    }

    private boolean canReadInternal(AuthSession session, Waybill waybill, Long merchantId) {
        if (isRole(session, RoleConstants.ADMIN)) return true;
        if (isRole(session, RoleConstants.MERCHANT)) return Objects.equals(waybill.getMerchantId(), merchantId);
        return Objects.equals(waybill.getCourierId(), session.userId());
    }

    private void assertMerchantOwnershipIfNeeded(AuthSession session, Waybill waybill) {
        if (isRole(session, RoleConstants.MERCHANT)
                && !Objects.equals(waybill.getMerchantId(), currentMerchantId(session))) {
            throw new BusinessException(404, "运单不存在或不属于当前商家");
        }
    }

    private void assertCourierOwnershipIfNeeded(AuthSession session, Waybill waybill) {
        if (isRole(session, RoleConstants.COURIER)
                && !Objects.equals(waybill.getCourierId(), session.userId())) {
            throw new BusinessException(404, "运单不存在或未分配给当前配送员");
        }
    }

    private Waybill requireIndexed(String waybillNo) {
        Waybill waybill = findByNo(waybillNo);
        if (waybill == null) {
            throw new BusinessException(404, "运单不存在");
        }
        return waybill;
    }

    private Waybill findByNo(String waybillNo) {
        return waybillIndex.get(normalizeWaybillNo(waybillNo));
    }

    private static String normalizeWaybillNo(String waybillNo) {
        if (waybillNo == null || waybillNo.isBlank()) {
            throw new BusinessException(400, "运单号不能为空");
        }
        return waybillNo.trim().toUpperCase(Locale.ROOT);
    }

    private static TrackingEvent lastEvent(Waybill waybill) {
        waybill.ensureTrackingEvents();
        return waybill.getTrackingEvents().getLast();
    }

    private static void requireStatus(Waybill waybill, WaybillStatus expected, String message) {
        if (waybill.getStatus() != expected) {
            throw new BusinessException(409, message + "，当前状态: " + waybill.getStatus());
        }
    }

    private static List<TrackingEvent> copyEvents(List<TrackingEvent> events) {
        return events.stream().map(TrackingEvent::copy).toList();
    }

    private static Comparator<Waybill> newestFirst() {
        return Comparator.comparing(Waybill::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Waybill::getId, Comparator.nullsLast(Comparator.reverseOrder()));
    }

    private static void requireStaff(AuthSession session) {
        requireRole(session, RoleConstants.ADMIN, RoleConstants.MERCHANT, RoleConstants.COURIER);
    }

    private static void requireRole(AuthSession session, String... roles) {
        if (session == null) {
            throw new BusinessException(401, "未登录或会话已过期");
        }
        for (String role : roles) {
            if (isRole(session, role)) return;
        }
        throw new BusinessException(403, "当前角色无权执行此操作");
    }

    private static boolean isRole(AuthSession session, String role) {
        return session != null && role.equalsIgnoreCase(session.role());
    }
}
