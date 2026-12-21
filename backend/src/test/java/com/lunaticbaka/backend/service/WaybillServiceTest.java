package com.lunaticbaka.backend.service;

import com.lunaticbaka.backend.auth.AuthSession;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.dto.waybill.ArriveStationRequest;
import com.lunaticbaka.backend.dto.waybill.CreateWaybillRequest;
import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.entity.Waybill;
import com.lunaticbaka.backend.entity.WaybillStatus;
import com.lunaticbaka.backend.service.impl.WaybillServiceImpl;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/** Phase 1 运单状态、权限、持久化和并发回归测试；全部使用独立临时 JSON 目录。 */
class WaybillServiceTest {
    @TempDir
    Path tempDir;

    private JsonFileStorageService storage;
    private StubUserService users;
    private StubCenterService centers;
    private StubMerchantService merchants;
    private WaybillServiceImpl service;

    @BeforeEach
    void setUp() {
        storage = new JsonFileStorageService(tempDir.toString());
        users = new StubUserService();
        centers = new StubCenterService();
        merchants = new StubMerchantService();
        users.add(user(1, "admin", RoleConstants.ADMIN, null));
        users.add(user(10, "customer_a", RoleConstants.CUSTOMER, null));
        users.add(user(11, "customer_b", RoleConstants.CUSTOMER, null));
        users.add(user(20, "merchant_a", RoleConstants.MERCHANT, 1L));
        users.add(user(21, "merchant_b", RoleConstants.MERCHANT, 2L));
        users.add(user(30, "courier_a", RoleConstants.COURIER, null));
        users.add(user(31, "courier_b", RoleConstants.COURIER, null));
        centers.add(center(1, "中心仓"));
        centers.add(center(2, "中转仓"));
        merchants.add(merchant(1, "商家甲"));
        merchants.add(merchant(2, "商家乙"));
        service = new WaybillServiceImpl(storage, users, centers, merchants);
        service.initialize();
    }

    @Test
    void customerAndStaffDataIsolationIsEnforcedByOwnership() {
        Waybill first = service.create(session(1, RoleConstants.ADMIN), request("WB-A-001", 10L, 1L));
        service.create(session(1, RoleConstants.ADMIN), request("WB-B-001", 11L, 2L));
        service.assign(session(1, RoleConstants.ADMIN), first.getWaybillNo(), 30L);

        assertEquals(1, service.listMy(session(10, RoleConstants.CUSTOMER)).size());
        assertEquals(1, service.listMy(session(11, RoleConstants.CUSTOMER)).size());
        BusinessException detail = assertThrows(BusinessException.class,
                () -> service.getMy(session(10, RoleConstants.CUSTOMER), "WB-B-001"));
        assertEquals(404, detail.getCode());
        BusinessException tracking = assertThrows(BusinessException.class,
                () -> service.getMyTracking(session(10, RoleConstants.CUSTOMER), "WB-B-001"));
        assertEquals(404, tracking.getCode());

        assertEquals(1, service.listInternal(session(30, RoleConstants.COURIER)).size());
        assertEquals("WB-A-001", service.listInternal(session(30, RoleConstants.COURIER)).get(0).getWaybillNo());
        assertEquals(1, service.listInternal(session(20, RoleConstants.MERCHANT)).size());
        assertThrows(BusinessException.class,
                () -> service.arrive(session(31, RoleConstants.COURIER), "WB-A-001", arrive("CENTER:2")));
        assertThrows(BusinessException.class,
                () -> service.ship(session(21, RoleConstants.MERCHANT), "WB-A-001"));
        assertThrows(BusinessException.class,
                () -> service.getMy(session(1, RoleConstants.ADMIN), "WB-A-001"));
    }

    @Test
    void stateMachineRejectsSkippingAndRepeatedArrivalDoesNotAppend() {
        service.create(session(1, RoleConstants.ADMIN), request("WB-STATE", 10L, 1L));
        assertCode(409, () -> service.deliver(session(1, RoleConstants.ADMIN), "WB-STATE"));
        service.assign(session(1, RoleConstants.ADMIN), "WB-STATE", 30L);
        service.ship(session(20, RoleConstants.MERCHANT), "WB-STATE");
        assertEquals(WaybillStatus.IN_TRANSIT, service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getStatus());

        ArriveStationRequest middle = arrive("CENTER:2");
        service.arrive(session(30, RoleConstants.COURIER), "WB-STATE", middle);
        int afterMiddle = service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getTrackingEvents().size();
        service.arrive(session(30, RoleConstants.COURIER), "WB-STATE", arrive("CENTER:2"));
        assertEquals(afterMiddle, service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getTrackingEvents().size());
        assertEquals(WaybillStatus.IN_TRANSIT, service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getStatus());

        service.arrive(session(30, RoleConstants.COURIER), "WB-STATE", arrive("MERCHANT:1"));
        assertEquals(WaybillStatus.ARRIVED, service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getStatus());
        int afterDestination = service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getTrackingEvents().size();
        service.arrive(session(30, RoleConstants.COURIER), "WB-STATE", arrive("MERCHANT:1"));
        assertEquals(afterDestination, service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getTrackingEvents().size());
        service.outForDelivery(session(30, RoleConstants.COURIER), "WB-STATE");
        service.deliver(session(30, RoleConstants.COURIER), "WB-STATE");
        int deliveredEvents = service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getTrackingEvents().size();
        service.deliver(session(30, RoleConstants.COURIER), "WB-STATE");
        assertEquals(deliveredEvents, service.getInternal(session(1, RoleConstants.ADMIN), "WB-STATE").getTrackingEvents().size());
        assertCode(409, () -> service.ship(session(1, RoleConstants.ADMIN), "WB-STATE"));
        assertCode(409, () -> service.outForDelivery(session(30, RoleConstants.COURIER), "WB-STATE"));
    }

    @Test
    void duplicateNumberInvalidStationAndCancelledTerminalStateAreRejected() {
        service.create(session(1, RoleConstants.ADMIN), request("WB-DUP", 10L, 1L));
        assertCode(409, () -> service.create(session(1, RoleConstants.ADMIN), request("wb-dup", 10L, 1L)));
        assertCode(400, () -> service.create(session(1, RoleConstants.ADMIN),
                withOrigin(request("WB-BAD-STATION", 10L, 1L), "CENTER:999")));
        service.cancel(session(20, RoleConstants.MERCHANT), "WB-DUP");
        assertCode(409, () -> service.ship(session(20, RoleConstants.MERCHANT), "WB-DUP"));
        assertCode(409, () -> service.deliver(session(1, RoleConstants.ADMIN), "WB-DUP"));
        assertCode(404, () -> service.getMyTracking(session(11, RoleConstants.CUSTOMER), "WB-DUP"));
    }

    @Test
    void restartRestoresLinkedEventsAndCorruptJsonIsNeverReplaced() throws Exception {
        service.create(session(1, RoleConstants.ADMIN), request("WB-RESTART", 10L, 1L));
        service.ship(session(1, RoleConstants.ADMIN), "WB-RESTART");
        service.arrive(session(1, RoleConstants.ADMIN), "WB-RESTART", arrive("CENTER:2"));
        int eventCount = service.getInternal(session(1, RoleConstants.ADMIN), "WB-RESTART").getTrackingEvents().size();

        WaybillServiceImpl restarted = new WaybillServiceImpl(storage, users, centers, merchants);
        restarted.initialize();
        Waybill restored = restarted.getInternal(session(1, RoleConstants.ADMIN), "WB-RESTART");
        assertEquals(WaybillStatus.IN_TRANSIT, restored.getStatus());
        assertEquals(eventCount, restored.getTrackingEvents().size());
        assertEquals("CENTER:2", restored.getTrackingEvents().getLast().getStationId());
        assertEquals("中心仓", restored.getOriginStationName());

        Path file = tempDir.resolve(JsonFileStorageService.WAYBILLS_FILE);
        String broken = "{ definitely-not-valid-json";
        Files.writeString(file, broken);
        WaybillServiceImpl brokenService = new WaybillServiceImpl(storage, users, centers, merchants);
        assertThrows(BusinessException.class, brokenService::initialize);
        assertEquals(broken, Files.readString(file));

        Files.writeString(file, "null");
        WaybillServiceImpl nullService = new WaybillServiceImpl(storage, users, centers, merchants);
        assertThrows(BusinessException.class, nullService::initialize);
        assertEquals("null", Files.readString(file));
    }

    @Test
    void failedSaveDoesNotExposeMemorySuccessOrChangeThePreviousFile() {
        FailingStorage failingStorage = new FailingStorage(tempDir.resolve("failing").toString());
        WaybillServiceImpl failingService = new WaybillServiceImpl(failingStorage, users, centers, merchants);
        failingService.initialize();
        failingService.create(session(1, RoleConstants.ADMIN), request("WB-FAIL", 10L, 1L));
        String before = readWaybillFile(failingStorage);
        failingStorage.fail = true;
        assertCode(500, () -> failingService.ship(session(1, RoleConstants.ADMIN), "WB-FAIL"));
        assertEquals(WaybillStatus.PENDING_SHIPMENT,
                failingService.getInternal(session(1, RoleConstants.ADMIN), "WB-FAIL").getStatus());
        assertEquals(before, readWaybillFile(failingStorage));

        FailingStorage createFailure = new FailingStorage(tempDir.resolve("create-failure").toString());
        createFailure.fail = true;
        WaybillServiceImpl createService = new WaybillServiceImpl(createFailure, users, centers, merchants);
        createService.initialize();
        assertCode(500, () -> createService.create(session(1, RoleConstants.ADMIN), request("WB-NO-COMMIT", 10L, 1L)));
        assertTrue(createService.listInternal(session(1, RoleConstants.ADMIN)).isEmpty());
    }

    @Test
    void concurrentCreatesKeepAllHashEntriesAndJsonEvents() throws Exception {
        int count = 16;
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Waybill>> jobs = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int n = i;
                jobs.add(() -> service.create(session(1, RoleConstants.ADMIN),
                        request("WB-CONCURRENT-" + n, n % 2 == 0 ? 10L : 11L, 1L)));
            }
            List<Future<Waybill>> results = executor.invokeAll(jobs);
            for (Future<Waybill> result : results) {
                assertNotNull(result.get().getId());
            }
        } finally {
            executor.shutdownNow();
        }
        assertEquals(count, service.listInternal(session(1, RoleConstants.ADMIN)).size());
        List<Waybill> persisted = storage.loadWaybills();
        assertEquals(count, persisted.size());
        assertEquals(count, persisted.stream().map(Waybill::getWaybillNo).distinct().count());
        assertEquals(count, persisted.stream().map(w -> w.getTrackingEvents().getFirst().getId()).distinct().count());
    }

    @Test
    void concurrentArrivalUpdatesDoNotLoseLinkedEvents() throws Exception {
        service.create(session(1, RoleConstants.ADMIN), request("WB-CONCURRENT-ARRIVAL", 10L, 1L));
        service.assign(session(1, RoleConstants.ADMIN), "WB-CONCURRENT-ARRIVAL", 30L);
        service.ship(session(1, RoleConstants.ADMIN), "WB-CONCURRENT-ARRIVAL");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Waybill> first = () -> {
                ready.countDown();
                start.await();
                return service.arrive(session(30, RoleConstants.COURIER), "WB-CONCURRENT-ARRIVAL", arrive("CENTER:2"));
            };
            Callable<Waybill> second = () -> {
                ready.countDown();
                start.await();
                return service.arrive(session(30, RoleConstants.COURIER), "WB-CONCURRENT-ARRIVAL", arrive("MERCHANT:2"));
            };
            Future<Waybill> firstResult = executor.submit(first);
            Future<Waybill> secondResult = executor.submit(second);
            ready.await();
            start.countDown();
            firstResult.get();
            secondResult.get();
        } finally {
            executor.shutdownNow();
        }
        Waybill current = service.getInternal(session(1, RoleConstants.ADMIN), "WB-CONCURRENT-ARRIVAL");
        assertEquals(5, current.getTrackingEvents().size());
        assertEquals(5, storage.loadWaybills().get(0).getTrackingEvents().size());
        assertEquals(5, current.getTrackingEvents().toListForward().stream().map(event -> event.getId()).distinct().count());
    }

    @Test
    void emptyTrackingListCanBeReadInBothDirections() {
        Waybill empty = new Waybill();
        empty.setWaybillNo("WB-EMPTY");
        empty.ensureTrackingEvents();
        assertTrue(empty.getTrackingEvents().isEmpty());
        assertTrue(empty.getTrackingEvents().toListForward().isEmpty());
        assertTrue(empty.getTrackingEvents().toListBackward().isEmpty());
    }

    private static String readWaybillFile(JsonFileStorageService storage) {
        try {
            return Files.readString(storage.getDataDir().resolve(JsonFileStorageService.WAYBILLS_FILE));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    private static ArriveStationRequest arrive(String stationId) {
        ArriveStationRequest request = new ArriveStationRequest();
        request.setStationId(stationId);
        return request;
    }

    private static CreateWaybillRequest request(String no, Long customerId, Long merchantId) {
        CreateWaybillRequest request = new CreateWaybillRequest();
        request.setWaybillNo(no);
        request.setCustomerId(customerId);
        request.setMerchantId(merchantId);
        request.setProductName("测试商品");
        request.setOriginStationId("CENTER:1");
        request.setDestinationStationId("MERCHANT:1");
        request.setPriority(2);
        request.setWeight(1.5);
        return request;
    }

    private static CreateWaybillRequest withOrigin(CreateWaybillRequest request, String origin) {
        request.setOriginStationId(origin);
        return request;
    }

    private static AuthSession session(long id, String role) {
        return new AuthSession("test", id, "user-" + id, role, LocalDateTime.now().plusHours(1));
    }

    private static User user(long id, String name, String role, Long merchantId) {
        User user = new User();
        user.setId(id);
        user.setUsername(name);
        user.setPassword("123456");
        user.setPhone("13800000000");
        user.setRole(role);
        user.setMerchantId(merchantId);
        user.setStatus(1);
        return user;
    }

    private static DistributionCenter center(long id, String name) {
        DistributionCenter center = new DistributionCenter();
        center.setId(id);
        center.setName(name);
        center.setStatus(1);
        return center;
    }

    private static Merchant merchant(long id, String name) {
        Merchant merchant = new Merchant();
        merchant.setId(id);
        merchant.setName(name);
        merchant.setStatus(1);
        return merchant;
    }

    private static void assertCode(int code, Runnable action) {
        BusinessException exception = assertThrows(BusinessException.class, action::run);
        assertEquals(code, exception.getCode());
    }

    private static class FailingStorage extends JsonFileStorageService {
        private boolean fail;

        FailingStorage(String directory) {
            super(directory);
        }

        @Override
        public void saveWaybills(List<Waybill> waybills) {
            if (fail) {
                throw new BusinessException(500, "模拟文件系统写入失败");
            }
            super.saveWaybills(waybills);
        }
    }

    private static class StubUserService implements UserService {
        private final List<User> store = new ArrayList<>();
        void add(User user) { store.add(user); }
        @Override public List<User> list() { return new ArrayList<>(store); }
        @Override public User getById(Long id) { return store.stream().filter(u -> Objects.equals(u.getId(), id)).findFirst().orElse(null); }
        @Override public User getByUsername(String username) { return store.stream().filter(u -> Objects.equals(u.getUsername(), username)).findFirst().orElse(null); }
        @Override public List<User> listByRole(String role) { return store.stream().filter(u -> role.equalsIgnoreCase(u.getRole())).toList(); }
        @Override public boolean save(User user) { if (user.getId() == null) user.setId((long) (store.size() + 1)); return store.add(user); }
        @Override public boolean updateById(User user) { store.removeIf(u -> Objects.equals(u.getId(), user.getId())); return store.add(user); }
        @Override public boolean removeById(Long id) { return store.removeIf(u -> Objects.equals(u.getId(), id)); }
    }

    private static class StubCenterService implements DistributionCenterService {
        private final List<DistributionCenter> store = new ArrayList<>();
        void add(DistributionCenter center) { store.add(center); }
        @Override public List<DistributionCenter> list() { return new ArrayList<>(store); }
        @Override public DistributionCenter getById(Long id) { return store.stream().filter(c -> Objects.equals(c.getId(), id)).findFirst().orElse(null); }
        @Override public List<DistributionCenter> listActive() { return list(); }
        @Override public boolean save(DistributionCenter center) { return store.add(center); }
        @Override public boolean updateById(DistributionCenter center) { return true; }
        @Override public boolean removeById(Long id) { return store.removeIf(c -> Objects.equals(c.getId(), id)); }
    }

    private static class StubMerchantService implements MerchantService {
        private final List<Merchant> store = new ArrayList<>();
        void add(Merchant merchant) { store.add(merchant); }
        @Override public List<Merchant> list() { return new ArrayList<>(store); }
        @Override public Merchant getById(Long id) { return store.stream().filter(m -> Objects.equals(m.getId(), id)).findFirst().orElse(null); }
        @Override public List<Merchant> listByCenterId(Long centerId) { return list(); }
        @Override public boolean save(Merchant merchant) { return store.add(merchant); }
        @Override public boolean updateById(Merchant merchant) { return true; }
        @Override public boolean removeById(Long id) { return store.removeIf(m -> Objects.equals(m.getId(), id)); }
    }
}
