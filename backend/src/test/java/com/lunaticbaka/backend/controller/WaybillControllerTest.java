package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.AuthInterceptor;
import com.lunaticbaka.backend.auth.AuthSession;
import com.lunaticbaka.backend.auth.AuthTokenService;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.GlobalExceptionHandler;
import com.lunaticbaka.backend.dto.waybill.ArriveStationRequest;
import com.lunaticbaka.backend.dto.waybill.CreateWaybillRequest;
import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.entity.Waybill;
import com.lunaticbaka.backend.service.DistributionCenterService;
import com.lunaticbaka.backend.service.MerchantService;
import com.lunaticbaka.backend.service.UserService;
import com.lunaticbaka.backend.service.impl.WaybillServiceImpl;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 使用真实控制器、认证拦截器和业务服务的 HTTP 合约测试，不用 Mock 运单业务结果。 */
class WaybillControllerTest {
    @TempDir
    Path tempDir;

    private WaybillServiceImpl waybillService;
    private AuthTokenService authTokenService;
    private MockMvc mockMvc;
    private StubUsers users;
    private String adminToken;
    private String customerAToken;
    private String customerBToken;
    private String merchantBToken;
    private String courierAToken;
    private String courierBToken;

    @BeforeEach
    void setUp() {
        users = new StubUsers();
        users.add(user(1, "admin", RoleConstants.ADMIN, null));
        users.add(user(10, "customer_a", RoleConstants.CUSTOMER, null));
        users.add(user(11, "customer_b", RoleConstants.CUSTOMER, null));
        users.add(user(20, "merchant_a", RoleConstants.MERCHANT, 1L));
        users.add(user(21, "merchant_b", RoleConstants.MERCHANT, 2L));
        users.add(user(30, "courier_a", RoleConstants.COURIER, null));
        users.add(user(31, "courier_b", RoleConstants.COURIER, null));
        StubCenters centers = new StubCenters();
        centers.add(center(1, "中心仓"));
        centers.add(center(2, "中转仓"));
        StubMerchants merchants = new StubMerchants();
        merchants.add(merchant(1, "商家甲"));
        merchants.add(merchant(2, "商家乙"));
        waybillService = new WaybillServiceImpl(new JsonFileStorageService(tempDir.toString()), users, centers, merchants);
        waybillService.initialize();
        authTokenService = new AuthTokenService(users, 24);
        mockMvc = MockMvcBuilders.standaloneSetup(new WaybillController(waybillService))
                .addInterceptors(new AuthInterceptor(authTokenService, true))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        adminToken = token("admin");
        customerAToken = token("customer_a");
        customerBToken = token("customer_b");
        merchantBToken = token("merchant_b");
        courierAToken = token("courier_a");
        courierBToken = token("courier_b");
    }

    @Test
    void unauthenticatedAndCustomerInternalRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/waybills/my")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/waybills").header("Authorization", bearer(customerAToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/waybills/options").header("Authorization", bearer(customerAToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/waybills/WB-NONE/ship").header("Authorization", bearer(customerAToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotReadAnotherCustomersDetailOrTrackingAndResponseIsSanitized() throws Exception {
        create("WB-HTTP-A", 10L, 1L);
        create("WB-HTTP-B", 11L, 2L);
        mockMvc.perform(get("/api/waybills/my").header("Authorization", bearer(customerAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].waybillNo").value("WB-HTTP-A"))
                .andExpect(jsonPath("$.data[0].customerId").doesNotExist())
                .andExpect(jsonPath("$.data[0].merchantId").doesNotExist());
        mockMvc.perform(get("/api/waybills/my/WB-HTTP-B").header("Authorization", bearer(customerAToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/waybills/my/WB-HTTP-B/tracking").header("Authorization", bearer(customerAToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/waybills/my/WB-HTTP-A").header("Authorization", bearer(customerAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackingEvents[0].operatorId").doesNotExist());
        // 另一个普通用户即使拿到运单号也不能读取。
        mockMvc.perform(get("/api/waybills/my/WB-HTTP-A").header("Authorization", bearer(customerBToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void courierAndMerchantCannotOperateAnotherOwnersWaybill() throws Exception {
        create("WB-HTTP-OWNER", 10L, 1L);
        waybillService.assign(session(1, RoleConstants.ADMIN), "WB-HTTP-OWNER", 30L);
        waybillService.ship(session(1, RoleConstants.ADMIN), "WB-HTTP-OWNER");
        ArriveStationRequest arrive = new ArriveStationRequest();
        arrive.setStationId("CENTER:2");

        mockMvc.perform(post("/api/waybills/WB-HTTP-OWNER/arrive")
                        .header("Authorization", bearer(courierBToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stationId\":\"CENTER:2\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/waybills/WB-HTTP-OWNER/ship")
                        .header("Authorization", bearer(merchantBToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/waybills/WB-HTTP-OWNER/arrive")
                        .header("Authorization", bearer(courierAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stationId\":\"CENTER:2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStationId").value("CENTER:2"));
        mockMvc.perform(get("/api/waybills").header("Authorization", bearer(courierBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void adminCanCreateAndReadBothTrackingOrdersThroughRealHttp() throws Exception {
        String body = """
                {"waybillNo":"WB-HTTP-CREATE","customerId":10,"merchantId":1,
                 "productName":"HTTP 商品","originStationId":"CENTER:1",
                 "destinationStationId":"MERCHANT:1","priority":3,"weight":2.5}
                """;
        mockMvc.perform(post("/api/waybills").header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_SHIPMENT"))
                .andExpect(jsonPath("$.data.trackingEvents.length()").value(1));
        mockMvc.perform(post("/api/waybills/WB-HTTP-CREATE/ship").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/waybills/WB-HTTP-CREATE/tracking?order=asc")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType").value("CREATED"));
        mockMvc.perform(get("/api/waybills/WB-HTTP-CREATE/tracking?order=desc")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].eventType").value("SHIPPED"));
        mockMvc.perform(get("/api/waybills/options").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stations.length()").value(4))
                .andExpect(jsonPath("$.data.customers.length()").value(2))
                .andExpect(jsonPath("$.data.couriers.length()").value(2));
    }

    private void create(String no, Long customerId, Long merchantId) {
        CreateWaybillRequest request = new CreateWaybillRequest();
        request.setWaybillNo(no);
        request.setCustomerId(customerId);
        request.setMerchantId(merchantId);
        request.setProductName("测试商品");
        request.setOriginStationId("CENTER:1");
        request.setDestinationStationId("MERCHANT:1");
        request.setPriority(1);
        request.setWeight(1.0);
        waybillService.create(session(1, RoleConstants.ADMIN), request);
    }

    private String token(String username) {
        return (String) authTokenService.login(username, "123456").get("token");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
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
        return center;
    }

    private static Merchant merchant(long id, String name) {
        Merchant merchant = new Merchant();
        merchant.setId(id);
        merchant.setName(name);
        return merchant;
    }

    private static class StubUsers implements UserService {
        private final List<User> store = new ArrayList<>();
        void add(User user) { store.add(user); }
        @Override public List<User> list() { return new ArrayList<>(store); }
        @Override public User getById(Long id) { return store.stream().filter(u -> Objects.equals(u.getId(), id)).findFirst().orElse(null); }
        @Override public User getByUsername(String username) { return store.stream().filter(u -> Objects.equals(u.getUsername(), username)).findFirst().orElse(null); }
        @Override public List<User> listByRole(String role) { return store.stream().filter(u -> role.equalsIgnoreCase(u.getRole())).toList(); }
        @Override public boolean save(User user) { return store.add(user); }
        @Override public boolean updateById(User user) { store.removeIf(u -> Objects.equals(u.getId(), user.getId())); return store.add(user); }
        @Override public boolean removeById(Long id) { return store.removeIf(u -> Objects.equals(u.getId(), id)); }
    }

    private static class StubCenters implements DistributionCenterService {
        private final List<DistributionCenter> store = new ArrayList<>();
        void add(DistributionCenter center) { store.add(center); }
        @Override public List<DistributionCenter> list() { return new ArrayList<>(store); }
        @Override public DistributionCenter getById(Long id) { return store.stream().filter(c -> Objects.equals(c.getId(), id)).findFirst().orElse(null); }
        @Override public List<DistributionCenter> listActive() { return list(); }
        @Override public boolean save(DistributionCenter center) { return store.add(center); }
        @Override public boolean updateById(DistributionCenter center) { return true; }
        @Override public boolean removeById(Long id) { return store.removeIf(c -> Objects.equals(c.getId(), id)); }
    }

    private static class StubMerchants implements MerchantService {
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
