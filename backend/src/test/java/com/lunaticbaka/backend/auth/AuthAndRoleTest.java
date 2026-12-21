package com.lunaticbaka.backend.auth;

import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 角色认证服务与权限拦截器单元测试
 */
class AuthAndRoleTest {

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    static class DummyProtectedController {
        @RequireRoles({RoleConstants.ADMIN})
        public void adminOnly() {
        }

        @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
        public void adminOrMerchant() {
        }
    }

    @Test
    void testLoginProfileAndLogoutLifecycle() {
        StubUserService userService = new StubUserService();
        User merchant = new User();
        merchant.setId(2L);
        merchant.setUsername("merchant_fresh");
        merchant.setPassword("123456");
        merchant.setPhone("13800000002");
        merchant.setRole(RoleConstants.MERCHANT);
        merchant.setStatus(1);
        userService.save(merchant);

        User disabled = new User();
        disabled.setId(9L);
        disabled.setUsername("locked_user");
        disabled.setPassword("123456");
        disabled.setPhone("13800000009");
        disabled.setRole(RoleConstants.COURIER);
        disabled.setStatus(0);
        userService.save(disabled);

        AuthTokenService authService = new AuthTokenService(userService, 24);

        // 错误密码 -> 401
        BusinessException wrongPwd = assertThrows(BusinessException.class,
                () -> authService.login("merchant_fresh", "wrong"));
        assertEquals(401, wrongPwd.getCode());

        // 禁用账号 -> 403
        BusinessException locked = assertThrows(BusinessException.class,
                () -> authService.login("locked_user", "123456"));
        assertEquals(403, locked.getCode());

        // 正常登录 -> 返回脱敏用户信息与 Token
        Map<String, Object> loginRes = authService.login("merchant_fresh", "123456");
        String token = (String) loginRes.get("token");
        assertNotNull(token);
        @SuppressWarnings("unchecked")
        Map<String, Object> userMap = (Map<String, Object>) loginRes.get("user");
        assertFalse(userMap.containsKey("password"));
        assertEquals(RoleConstants.MERCHANT, userMap.get("role"));

        // 修改个人资料与密码
        assertThrows(BusinessException.class, () -> authService.updateProfile(
                2L, null, null, null, null, null, null, "badOld", "newPass123"));
        authService.updateProfile(2L, "13999999999", "新地址", 5.0, 6.0, "新签名", null, "123456", "newPass123");
        assertEquals("13999999999", userService.getById(2L).getPhone());
        assertEquals("newPass123", userService.getById(2L).getPassword());

        // 跨服务实例（模拟后端重启/热加载）Token 依然有效
        AuthTokenService restartedAuthService = new AuthTokenService(userService, 24);
        AuthSession restoredSession = restartedAuthService.verifyToken(token);
        assertNotNull(restoredSession);
        assertEquals("merchant_fresh", restoredSession.username());
        assertEquals(RoleConstants.MERCHANT, restoredSession.role());

        // 篡改签名后的伪造 Token 必须被拒绝
        assertNull(restartedAuthService.verifyToken(token + "tampered"));

        // 登出后 Token 失效
        authService.logout(token);
        assertNull(authService.verifyToken(token));

        // 公开注册：所有工作人员角色均不能自助注册，只能由管理员创建或授权。
        BusinessException adminBlocked = assertThrows(BusinessException.class,
                () -> authService.register("hacker_admin", "123456", "13900001111", RoleConstants.ADMIN, "", ""));
        assertEquals(403, adminBlocked.getCode());

        BusinessException courierBlocked = assertThrows(BusinessException.class,
                () -> authService.register("new_courier", "123456", "13900002222", RoleConstants.COURIER, "城西站", "新人配送员"));
        assertEquals(403, courierBlocked.getCode());

        Map<String, Object> regRes = authService.register("new_customer", "123456", "13900002222", RoleConstants.CUSTOMER, "城西站", "普通用户");
        assertNotNull(regRes.get("token"));
        assertNotNull(userService.getByUsername("new_customer"));
        assertEquals(RoleConstants.CUSTOMER, userService.getByUsername("new_customer").getRole());
    }

    @Test
    void testAuthInterceptorRoleEnforcement() throws Exception {
        StubUserService userService = new StubUserService();
        User merchant = new User();
        merchant.setId(2L);
        merchant.setUsername("merchant_fresh");
        merchant.setPassword("123456");
        merchant.setPhone("13800000002");
        merchant.setRole(RoleConstants.MERCHANT);
        merchant.setStatus(1);
        userService.save(merchant);

        AuthTokenService authService = new AuthTokenService(userService, 24);
        AuthInterceptor interceptor = new AuthInterceptor(authService, true);
        String merchantToken = (String) authService.login("merchant_fresh", "123456").get("token");

        DummyProtectedController controller = new DummyProtectedController();
        HandlerMethod adminOnlyMethod = new HandlerMethod(controller, DummyProtectedController.class.getMethod("adminOnly"));
        HandlerMethod adminOrMerchantMethod = new HandlerMethod(controller, DummyProtectedController.class.getMethod("adminOrMerchant"));

        // 1) 无 Token -> 401
        MockHttpServletRequest unauthReq = new MockHttpServletRequest("GET", "/api/users");
        BusinessException ex401 = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(unauthReq, new MockHttpServletResponse(), adminOnlyMethod));
        assertEquals(401, ex401.getCode());

        // 2) MERCHANT 访问 ADMIN 专属接口 -> 403
        MockHttpServletRequest forbiddenReq = new MockHttpServletRequest("GET", "/api/users");
        forbiddenReq.addHeader("Authorization", "Bearer " + merchantToken);
        BusinessException ex403 = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(forbiddenReq, new MockHttpServletResponse(), adminOnlyMethod));
        assertEquals(403, ex403.getCode());

        // 3) MERCHANT 访问允许 MERCHANT 的接口 -> 放行
        MockHttpServletRequest okReq = new MockHttpServletRequest("POST", "/api/products");
        okReq.addHeader("X-Auth-Token", merchantToken);
        assertTrue(interceptor.preHandle(okReq, new MockHttpServletResponse(), adminOrMerchantMethod));
        assertNotNull(AuthContext.get());
        assertEquals(RoleConstants.MERCHANT, AuthContext.get().role());
    }

    private static class StubUserService implements UserService {
        private final List<User> store = new ArrayList<>();
        @Override public List<User> list() { return new ArrayList<>(store); }
        @Override public User getById(Long id) { return store.stream().filter(u -> Objects.equals(u.getId(), id)).findFirst().orElse(null); }
        @Override public User getByUsername(String username) { return store.stream().filter(u -> Objects.equals(u.getUsername(), username)).findFirst().orElse(null); }
        @Override public List<User> listByRole(String role) { return store; }
        @Override public boolean save(User user) { return store.add(user); }
        @Override public boolean updateById(User user) { store.removeIf(u -> Objects.equals(u.getId(), user.getId())); return store.add(user); }
        @Override public boolean removeById(Long id) { return store.removeIf(u -> Objects.equals(u.getId(), id)); }
    }
}
