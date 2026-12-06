package com.lunaticbaka.backend.storage;

import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.service.DistributionCenterService;
import com.lunaticbaka.backend.service.MerchantService;
import com.lunaticbaka.backend.service.ProductService;
import com.lunaticbaka.backend.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * hybrid 混合持久化启动引导器
 *
 * <p>程序启动时自动检查：
 * 1) 若数据库对应表为空且 backend/data/*.json 存在已有数据，则从文件读取并导入数据库；
 * 2) 若数据库已有数据，则将最新数据反向同步保存至本地 JSON 数据文件，保持双端一致。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "storage.auto-bootstrap", havingValue = "true", matchIfMissing = true)
public class DataBootstrapRunner implements ApplicationRunner {

    private final JsonFileStorageService fileStorageService;
    private final UserService userService;
    private final DistributionCenterService centerService;
    private final MerchantService merchantService;
    private final ProductService productService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            bootstrapUsers();
            bootstrapCenters();
            bootstrapMerchants();
            bootstrapProducts();
            log.info("[HybridStorage] 启动文件数据加载与同步完成，数据目录: {}", fileStorageService.getDataDir());
        } catch (Exception ex) {
            log.warn("[HybridStorage] 启动自动同步跳过（可能尚未初始化数据库表）: {}", ex.getMessage());
        }
    }

    private void bootstrapUsers() {
        List<User> fromFile = fileStorageService.loadUsers();
        LocalDateTime now = LocalDateTime.now();
        int inserted = 0;
        for (User u : fromFile) {
            if (u.getUsername() == null || u.getUsername().isBlank()) {
                continue;
            }
            if (userService.getByUsername(u.getUsername()) == null) {
                u.setId(null);
                if (u.getCreateTime() == null) u.setCreateTime(now);
                u.setUpdateTime(now);
                userService.save(u);
                inserted++;
            }
        }
        if (inserted > 0) {
            log.info("[HybridStorage] 从 {} 补齐导入了 {} 条用户记录", JsonFileStorageService.USERS_FILE, inserted);
        } else {
            List<User> existing = userService.list();
            if (!existing.isEmpty()) {
                fileStorageService.saveUsers(existing);
            }
        }
    }

    private void bootstrapCenters() {
        List<DistributionCenter> existing = centerService.list();
        if (existing.isEmpty()) {
            List<DistributionCenter> fromFile = fileStorageService.loadCenters();
            LocalDateTime now = LocalDateTime.now();
            for (DistributionCenter c : fromFile) {
                c.setId(null);
                if (c.getCreateTime() == null) c.setCreateTime(now);
                c.setUpdateTime(now);
                centerService.save(c);
            }
        } else {
            fileStorageService.saveCenters(existing);
        }
    }

    private void bootstrapMerchants() {
        List<Merchant> existing = merchantService.list();
        if (existing.isEmpty()) {
            List<Merchant> fromFile = fileStorageService.loadMerchants();
            LocalDateTime now = LocalDateTime.now();
            for (Merchant m : fromFile) {
                m.setId(null);
                if (m.getCreateTime() == null) m.setCreateTime(now);
                m.setUpdateTime(now);
                merchantService.save(m);
            }
        } else {
            fileStorageService.saveMerchants(existing);
        }
    }

    private void bootstrapProducts() {
        List<Product> existing = productService.list();
        if (existing.isEmpty()) {
            List<Product> fromFile = fileStorageService.loadProducts();
            LocalDateTime now = LocalDateTime.now();
            for (Product p : fromFile) {
                p.setId(null);
                if (p.getCreateTime() == null) p.setCreateTime(now);
                p.setUpdateTime(now);
                productService.save(p);
            }
        } else {
            fileStorageService.saveProducts(existing);
        }
    }
}
