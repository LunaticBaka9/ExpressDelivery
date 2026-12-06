package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.service.DistributionCenterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/centers")
@RequiredArgsConstructor
public class DistributionCenterController {

    private final DistributionCenterService distributionCenterService;

    @GetMapping
    @RequireRoles
    public Result<List<DistributionCenter>> list(@RequestParam(required = false) Boolean activeOnly) {
        if (Boolean.TRUE.equals(activeOnly)) {
            return Result.success(distributionCenterService.listActive());
        }
        return Result.success(distributionCenterService.list());
    }

    @GetMapping("/{id}")
    @RequireRoles
    public Result<DistributionCenter> getById(@PathVariable Long id) {
        DistributionCenter center = distributionCenterService.getById(id);
        return center != null ? Result.success(center) : Result.error(404, "配送中心不存在");
    }

    @PostMapping
    @RequireRoles({RoleConstants.ADMIN})
    public Result<DistributionCenter> create(@Valid @RequestBody DistributionCenter center) {
        LocalDateTime now = LocalDateTime.now();
        if (center.getStatus() == null) {
            center.setStatus(1);
        }
        center.setCreateTime(now);
        center.setUpdateTime(now);
        distributionCenterService.save(center);
        return Result.success(center);
    }

    @PutMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN})
    public Result<DistributionCenter> update(@PathVariable Long id, @RequestBody DistributionCenter center) {
        center.setId(id);
        center.setUpdateTime(LocalDateTime.now());
        boolean updated = distributionCenterService.updateById(center);
        return updated ? Result.success(distributionCenterService.getById(id)) : Result.error(404, "配送中心不存在或更新失败");
    }

    @DeleteMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN})
    public Result<Void> delete(@PathVariable Long id) {
        boolean removed = distributionCenterService.removeById(id);
        return removed ? Result.success() : Result.error(404, "配送中心不存在");
    }
}
