package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@RequireRoles({RoleConstants.ADMIN})
public class UserController {

    private final UserService userService;

    @GetMapping
    public Result<List<User>> list(@RequestParam(required = false) String role) {
        if (role != null && !role.isBlank()) {
            return Result.success(userService.listByRole(role));
        }
        return Result.success(userService.list());
    }

    @GetMapping("/{id}")
    public Result<User> getById(@PathVariable Long id) {
        User user = userService.getById(id);
        return user != null ? Result.success(user) : Result.error(404, "用户不存在");
    }

    @PostMapping
    public Result<User> create(@Valid @RequestBody User user) {
        if (userService.getByUsername(user.getUsername()) != null) {
            throw new BusinessException(409, "用户名已存在: " + user.getUsername());
        }
        LocalDateTime now = LocalDateTime.now();
        if (user.getStatus() == null) {
            user.setStatus(1);
        }
        if (user.getRole() == null || user.getRole().isBlank()) {
            user.setRole("CUSTOMER");
        }
        user.setCreateTime(now);
        user.setUpdateTime(now);
        userService.save(user);
        return Result.success(user);
    }

    @PutMapping("/{id}")
    public Result<User> update(@PathVariable Long id, @RequestBody User user) {
        user.setId(id);
        user.setUpdateTime(LocalDateTime.now());
        boolean updated = userService.updateById(user);
        return updated ? Result.success(userService.getById(id)) : Result.error(404, "用户不存在或更新失败");
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        boolean removed = userService.removeById(id);
        return removed ? Result.success() : Result.error(404, "用户不存在");
    }
}
