package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.service.MerchantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/merchants")
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantService merchantService;

    @GetMapping
    @RequireRoles
    public Result<List<Merchant>> list(@RequestParam(required = false) Long centerId) {
        if (centerId != null) {
            return Result.success(merchantService.listByCenterId(centerId));
        }
        return Result.success(merchantService.list());
    }

    @GetMapping("/{id}")
    @RequireRoles
    public Result<Merchant> getById(@PathVariable Long id) {
        Merchant merchant = merchantService.getById(id);
        return merchant != null ? Result.success(merchant) : Result.error(404, "商家不存在");
    }

    @PostMapping
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<Merchant> create(@Valid @RequestBody Merchant merchant) {
        LocalDateTime now = LocalDateTime.now();
        if (merchant.getStatus() == null) {
            merchant.setStatus(1);
        }
        if (merchant.getPriorityLevel() == null) {
            merchant.setPriorityLevel(1);
        }
        merchant.setCreateTime(now);
        merchant.setUpdateTime(now);
        merchantService.save(merchant);
        return Result.success(merchant);
    }

    @PutMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<Merchant> update(@PathVariable Long id, @RequestBody Merchant merchant) {
        merchant.setId(id);
        merchant.setUpdateTime(LocalDateTime.now());
        boolean updated = merchantService.updateById(merchant);
        return updated ? Result.success(merchantService.getById(id)) : Result.error(404, "商家不存在或更新失败");
    }

    @DeleteMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN})
    public Result<Void> delete(@PathVariable Long id) {
        boolean removed = merchantService.removeById(id);
        return removed ? Result.success() : Result.error(404, "商家不存在");
    }
}
