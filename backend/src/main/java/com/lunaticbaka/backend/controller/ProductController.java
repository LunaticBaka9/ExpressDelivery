package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    @RequireRoles
    public Result<List<Product>> list(@RequestParam(required = false) Long merchantId,
                                      @RequestParam(required = false) String category) {
        if (merchantId != null) {
            return Result.success(productService.listByMerchantId(merchantId));
        }
        if (category != null && !category.isBlank()) {
            return Result.success(productService.listByCategory(category));
        }
        return Result.success(productService.list());
    }

    @GetMapping("/{id}")
    @RequireRoles
    public Result<Product> getById(@PathVariable Long id) {
        Product product = productService.getById(id);
        return product != null ? Result.success(product) : Result.error(404, "商品不存在");
    }

    @PostMapping
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<Product> create(@Valid @RequestBody Product product) {
        LocalDateTime now = LocalDateTime.now();
        if (product.getStatus() == null) {
            product.setStatus(1);
        }
        if (product.getPriorityLevel() == null) {
            product.setPriorityLevel(1);
        }
        product.setCreateTime(now);
        product.setUpdateTime(now);
        productService.save(product);
        return Result.success(product);
    }

    @PutMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<Product> update(@PathVariable Long id, @RequestBody Product product) {
        product.setId(id);
        product.setUpdateTime(LocalDateTime.now());
        boolean updated = productService.updateById(product);
        return updated ? Result.success(productService.getById(id)) : Result.error(404, "商品不存在或更新失败");
    }

    @DeleteMapping("/{id}")
    @RequireRoles({RoleConstants.ADMIN, RoleConstants.MERCHANT})
    public Result<Void> delete(@PathVariable Long id) {
        boolean removed = productService.removeById(id);
        return removed ? Result.success() : Result.error(404, "商品不存在");
    }
}
