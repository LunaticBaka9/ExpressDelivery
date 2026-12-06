package com.lunaticbaka.backend.auth;

import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录认证、会话 Token 管理与个人信息修改服务
 *
 * <p>使用基于 HMAC-SHA256 签名的无状态自包含 Token，重启后端或 DevTools 热重载不会丢失登录态；
 * 同时维护已注销 Token 黑名单以支持主动登出失效。
 */
@Service
public class AuthTokenService {

    private static final String DEFAULT_SECRET = "express-delivery-dev-hmac-secret-2026";
    private static final String HMAC_ALG = "HmacSHA256";
    private static final Base64.Encoder B64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_URL_DECODER = Base64.getUrlDecoder();

    private final UserService userService;
    private final long expireHours;
    private final byte[] secretBytes;
    private final Set<String> revokedTokens = ConcurrentHashMap.newKeySet();

    public AuthTokenService(UserService userService, long expireHours) {
        this(userService, expireHours, DEFAULT_SECRET);
    }

    @Autowired
    public AuthTokenService(
            UserService userService,
            @Value("${auth.token-expire-hours:24}") long expireHours,
            @Value("${auth.token-secret:" + DEFAULT_SECRET + "}") String tokenSecret
    ) {
        this.userService = userService;
        this.expireHours = Math.max(1L, expireHours);
        String effectiveSecret = (tokenSecret == null || tokenSecret.isBlank()) ? DEFAULT_SECRET : tokenSecret;
        this.secretBytes = effectiveSecret.getBytes(StandardCharsets.UTF_8);
    }

    public Map<String, Object> register(
            String username,
            String password,
            String phone,
            String role,
            String address,
            String signature
    ) {
        if (username == null || username.isBlank()) {
            throw new BusinessException(400, "用户名不能为空");
        }
        String trimmedUsername = username.trim();
        if (trimmedUsername.length() < 3 || trimmedUsername.length() > 32) {
            throw new BusinessException(400, "用户名长度需在 3~32 位之间");
        }
        if (password == null || password.length() < 6) {
            throw new BusinessException(400, "密码长度不能少于 6 位");
        }
        if (phone == null || phone.isBlank()) {
            throw new BusinessException(400, "手机号不能为空");
        }
        if (userService.getByUsername(trimmedUsername) != null) {
            throw new BusinessException(409, "用户名已存在: " + trimmedUsername);
        }

        // 公开注册不允许直接注册为 ADMIN，仅允许 MERCHANT / COURIER / CUSTOMER
        String normalizedRole = (role == null || role.isBlank())
                ? RoleConstants.CUSTOMER
                : role.trim().toUpperCase();
        if (!RoleConstants.MERCHANT.equals(normalizedRole)
                && !RoleConstants.COURIER.equals(normalizedRole)
                && !RoleConstants.CUSTOMER.equals(normalizedRole)) {
            throw new BusinessException(400, "公开注册仅支持选择合作商家、配送员或顾客角色");
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setUsername(trimmedUsername);
        user.setPassword(password);
        user.setPhone(phone.trim());
        user.setRole(normalizedRole);
        user.setAddress(address == null ? "" : address.trim());
        user.setSignature(signature == null ? "" : signature.trim());
        user.setAvatar("");
        user.setStatus(1);
        user.setCreateTime(now);
        user.setUpdateTime(now);
        user.setLastLoginTime(now);
        userService.save(user);

        LocalDateTime expireAt = now.plusHours(expireHours);
        String token = issueSignedToken(user.getId(), user.getUsername(), normalizedRole, expireAt);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("token", token);
        payload.put("expireAt", expireAt);
        payload.put("user", sanitizeUser(user));
        return payload;
    }

    public Map<String, Object> login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BusinessException(400, "用户名和密码不能为空");
        }
        User user = userService.getByUsername(username.trim());
        if (user == null) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException(403, "该账号已被禁用，请联系管理员");
        }
        String storedPwd = user.getPassword() == null ? "" : user.getPassword();
        if (!storedPwd.equals(password)) {
            throw new BusinessException(401, "用户名或密码错误");
        }

        LocalDateTime now = LocalDateTime.now();
        user.setLastLoginTime(now);
        user.setUpdateTime(now);
        userService.updateById(user);

        String role = (user.getRole() == null || user.getRole().isBlank()) ? RoleConstants.CUSTOMER : user.getRole().toUpperCase();
        LocalDateTime expireAt = now.plusHours(expireHours);
        String token = issueSignedToken(user.getId(), user.getUsername(), role, expireAt);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("token", token);
        payload.put("expireAt", expireAt);
        payload.put("user", sanitizeUser(user));
        return payload;
    }

    public AuthSession verifyToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String trimmed = token.trim();
        if (revokedTokens.contains(trimmed)) {
            return null;
        }
        String[] parts = trimmed.split("\\.");
        if (parts.length != 6) {
            return null;
        }
        try {
            String payload = String.join(".", parts[0], parts[1], parts[2], parts[3], parts[4]);
            byte[] expectedSig = sign(payload);
            byte[] actualSig = B64_URL_DECODER.decode(parts[5]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                return null;
            }
            Long userId = Long.parseLong(parts[0]);
            String username = new String(B64_URL_DECODER.decode(parts[1]), StandardCharsets.UTF_8);
            String role = new String(B64_URL_DECODER.decode(parts[2]), StandardCharsets.UTF_8);
            long expireEpochSeconds = Long.parseLong(parts[3]);
            LocalDateTime expireAt = LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(expireEpochSeconds), ZoneId.systemDefault());
            AuthSession session = new AuthSession(trimmed, userId, username, role, expireAt);
            return session.isExpired() ? null : session;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            revokedTokens.add(token.trim());
        }
    }

    private String issueSignedToken(Long userId, String username, String role, LocalDateTime expireAt) {
        long safeUserId = userId == null ? 0L : userId;
        String encodedUser = B64_URL_ENCODER.encodeToString(username.getBytes(StandardCharsets.UTF_8));
        String encodedRole = B64_URL_ENCODER.encodeToString(role.getBytes(StandardCharsets.UTF_8));
        long expireEpoch = expireAt.atZone(ZoneId.systemDefault()).toEpochSecond();
        String nonce = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String payload = String.join(".",
                String.valueOf(safeUserId), encodedUser, encodedRole, String.valueOf(expireEpoch), nonce);
        String sig = B64_URL_ENCODER.encodeToString(sign(payload));
        return payload + "." + sig;
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALG));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Token 签名计算失败", ex);
        }
    }

    public Map<String, Object> getCurrentProfile(Long userId) {
        User user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(404, "当前用户不存在");
        }
        return sanitizeUser(user);
    }

    public Map<String, Object> updateProfile(
            Long userId,
            String phone,
            String address,
            Double coordX,
            Double coordY,
            String signature,
            String avatar,
            String oldPassword,
            String newPassword
    ) {
        User user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(404, "当前用户不存在");
        }
        if (phone != null && !phone.isBlank()) {
            user.setPhone(phone.trim());
        }
        if (address != null) {
            user.setAddress(address.trim());
        }
        if (coordX != null) {
            user.setCoordX(coordX);
        }
        if (coordY != null) {
            user.setCoordY(coordY);
        }
        if (signature != null) {
            user.setSignature(signature.trim());
        }
        if (avatar != null) {
            user.setAvatar(avatar.trim());
        }
        if (newPassword != null && !newPassword.isBlank()) {
            String currentPwd = user.getPassword() == null ? "" : user.getPassword();
            if (oldPassword == null || !currentPwd.equals(oldPassword)) {
                throw new BusinessException(400, "原密码校验失败，无法修改密码");
            }
            if (newPassword.length() < 6) {
                throw new BusinessException(400, "新密码长度不能少于 6 位");
            }
            user.setPassword(newPassword);
        }
        user.setUpdateTime(LocalDateTime.now());
        userService.updateById(user);
        return sanitizeUser(user);
    }

    /**
     * 脱敏返回用户信息，隐藏密码字段
     */
    public static Map<String, Object> sanitizeUser(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("username", user.getUsername());
        map.put("phone", user.getPhone());
        map.put("role", user.getRole());
        map.put("address", user.getAddress());
        map.put("coordX", user.getCoordX());
        map.put("coordY", user.getCoordY());
        map.put("avatar", user.getAvatar());
        map.put("signature", user.getSignature());
        map.put("status", user.getStatus());
        map.put("lastLoginTime", user.getLastLoginTime());
        map.put("createTime", user.getCreateTime());
        return map;
    }
}
