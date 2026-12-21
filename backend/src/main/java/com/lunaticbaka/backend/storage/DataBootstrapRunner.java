package com.lunaticbaka.backend.storage;

import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.entity.RoadEdge;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.service.DistributionCenterService;
import com.lunaticbaka.backend.service.MerchantService;
import com.lunaticbaka.backend.service.ProductService;
import com.lunaticbaka.backend.service.RoadEdgeService;
import com.lunaticbaka.backend.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.List;

/**
 * hybrid 混合持久化启动引导器
 *
 * <p>程序启动时自动检查：
 * 1) 若 road_edges 表尚未创建，先自动建表；
 * 2) 若数据库对应表为空且 backend/data/*.json 存在已有数据，则从文件读取并导入数据库；
 * 3) 若数据库已有数据，则将最新数据反向同步保存至本地 JSON 数据文件，保持双端一致。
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
    private final RoadEdgeService roadEdgeService;
    private final DataSource dataSource;

    @Override
    public void run(ApplicationArguments args) {
        try {
            ensureRoadEdgesTableExists();
            ensureUserMerchantLinkColumnExists();
            bootstrapUsers();
            bootstrapCenters();
            bootstrapMerchants();
            bootstrapProducts();
            bootstrapRoads();
            log.info("[HybridStorage] 启动文件数据加载与同步完成，数据目录: {}", fileStorageService.getDataDir());
        } catch (Exception ex) {
            log.warn("[HybridStorage] 启动自动同步跳过（可能尚未初始化数据库表）: {}", ex.getMessage());
        }
    }

    /** 仅增加显式商家关联列，不修改任何已有账号角色或商家名称。 */
    private void ensureUserMerchantLinkColumnExists() {
        String checkSql = "SELECT COUNT(*) FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'merchant_id'";
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery(checkSql)) {
                if (rs.next() && rs.getLong(1) == 0) {
                    stmt.execute("ALTER TABLE `users` ADD COLUMN `merchant_id` BIGINT DEFAULT NULL "
                            + "COMMENT '商家账号显式关联的商家ID' AFTER `role`");
                }
            }
        } catch (Exception ex) {
            log.warn("[HybridStorage] 自动检查 users.merchant_id 失败: {}", ex.getMessage());
        }
    }

    private void ensureRoadEdgesTableExists() {
        String ddl = """
                CREATE TABLE IF NOT EXISTS `road_edges` (
                    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '路段ID',
                    `center_id` BIGINT DEFAULT NULL COMMENT '所属配送中心ID',
                    `from_site_no` VARCHAR(64) NOT NULL COMMENT '端点A站点编号',
                    `to_site_no` VARCHAR(64) NOT NULL COMMENT '端点B站点编号',
                    `distance` DOUBLE NOT NULL COMMENT '路段距离(km)',
                    `base_time_min` DOUBLE DEFAULT NULL COMMENT '基准通行时间(min)',
                    `status` TINYINT DEFAULT 1 COMMENT '通车状态(1-通车,0-封路)',
                    `road_level` VARCHAR(32) DEFAULT 'NORMAL' COMMENT '道路等级(预留)',
                    `traffic_factor` DOUBLE DEFAULT 1.0 COMMENT '路段拥堵系数(预留)',
                    `geometry_json` TEXT DEFAULT NULL COMMENT '真实道路几何点串JSON(预留)',
                    `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
                    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    PRIMARY KEY (`id`),
                    KEY `idx_road_edges_center_id` (`center_id`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='双向无向道路表'
                """;
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(ddl);
        } catch (Exception ex) {
            log.warn("[HybridStorage] 自动检查 road_edges 表结构失败: {}", ex.getMessage());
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

    private void bootstrapRoads() {
        List<RoadEdge> existing = roadEdgeService.list();
        if (existing.isEmpty()) {
            List<RoadEdge> fromFile = fileStorageService.loadRoads();
            LocalDateTime now = LocalDateTime.now();
            for (RoadEdge r : fromFile) {
                r.setId(null);
                if (r.getCreateTime() == null) r.setCreateTime(now);
                r.setUpdateTime(now);
                roadEdgeService.save(r);
            }
        } else {
            fileStorageService.saveRoads(existing);
        }
    }
}
