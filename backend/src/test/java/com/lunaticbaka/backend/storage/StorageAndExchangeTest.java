package com.lunaticbaka.backend.storage;

import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.service.DistributionCenterService;
import com.lunaticbaka.backend.service.MerchantService;
import com.lunaticbaka.backend.service.ProductService;
import com.lunaticbaka.backend.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JSON 原子文件存储与 Excel/CSV 导入导出单元测试
 */
class StorageAndExchangeTest {

    @Test
    void testJsonFileStorageRoundTrip(@TempDir Path tempDir) {
        JsonFileStorageService storage = new JsonFileStorageService(tempDir.toString());
        User u = new User();
        u.setId(1L);
        u.setUsername("admin");
        u.setPhone("13800000001");
        u.setRole("ADMIN");
        u.setStatus(1);

        storage.saveUsers(List.of(u));
        List<User> loaded = storage.loadUsers();
        assertEquals(1, loaded.size());
        assertEquals("admin", loaded.get(0).getUsername());
        assertTrue(storage.listSnapshotFiles().stream()
                .anyMatch(m -> JsonFileStorageService.USERS_FILE.equals(m.get("fileName")) && Boolean.TRUE.equals(m.get("exists"))));
    }

    @Test
    void testCsvAndExcelExportImportRoundTrip(@TempDir Path tempDir) {
        JsonFileStorageService storage = new JsonFileStorageService(tempDir.toString());
        InMemoryProductService productService = new InMemoryProductService();
        Product p1 = new Product();
        p1.setId(1L);
        p1.setMerchantId(10L);
        p1.setName("冷链车厘子, 特大果");
        p1.setCategory("生鲜");
        p1.setPrice(new BigDecimal("168.50"));
        p1.setWeight(2.5);
        p1.setVolume(0.015);
        p1.setStock(50);
        p1.setPriorityLevel(3);
        p1.setDescription("含逗号和\"引号\"测试");
        p1.setStatus(1);
        productService.save(p1);

        TabularDataExchangeService exchange = new TabularDataExchangeService(
                new InMemoryUserService(),
                new InMemoryCenterService(),
                new InMemoryMerchantService(),
                productService,
                storage
        );

        // 1) CSV 导出 -> 清空内存 -> 重新导入验证（含逗号与引号转义）
        byte[] csvBytes = exchange.exportCsv("products");
        assertTrue(new String(csvBytes, StandardCharsets.UTF_8).contains("冷链车厘子, 特大果"));

        productService.clear();
        TabularDataExchangeService.ImportSummary csvSummary =
                exchange.importCsv("products", new ByteArrayInputStream(csvBytes));
        assertEquals(1, csvSummary.importedCount());
        assertEquals(0, csvSummary.errors().size());
        assertEquals("含逗号和\"引号\"测试", productService.list().get(0).getDescription());

        // 2) Excel (.xlsx) 导出 -> 清空内存 -> 重新导入验证
        byte[] xlsxBytes = exchange.exportExcel("products");
        assertTrue(xlsxBytes.length > 100);

        productService.clear();
        TabularDataExchangeService.ImportSummary xlsxSummary =
                exchange.importExcel("products", new ByteArrayInputStream(xlsxBytes));
        assertEquals(1, xlsxSummary.importedCount());
        assertEquals("冷链车厘子, 特大果", productService.list().get(0).getName());

        // 验证 hybrid 自动同步写回 JSON 文件
        assertEquals(1, storage.loadProducts().size());

        // 3) 容错测试：非法数值与缺少必填字段行应被记录错误而不崩溃
        String badCsv = "id,merchantId,name,category,price,weight,volume,stock,priorityLevel,description,status\n"
                + ",10,有效商品,日用,20.0,1.0,0.01,10,1,正常行,1\n"
                + ",,缺少商家和名称,日用,abc,1.0,0.01,10,1,错误行,1\n"
                + ",,,,,,,,,,\n";
        TabularDataExchangeService.ImportSummary badSummary =
                exchange.importCsv("products", new ByteArrayInputStream(badCsv.getBytes(StandardCharsets.UTF_8)));
        assertEquals(1, badSummary.importedCount());
        assertEquals(1, badSummary.errors().size());
        assertEquals(2, badSummary.skippedCount());
    }

    // ==================== 轻量内存桩实现，脱离数据库独立测试 ====================

    private static class InMemoryUserService implements UserService {
        private final List<User> store = new ArrayList<>();
        @Override public List<User> list() { return new ArrayList<>(store); }
        @Override public User getById(Long id) { return store.stream().filter(u -> Objects.equals(u.getId(), id)).findFirst().orElse(null); }
        @Override public User getByUsername(String username) { return store.stream().filter(u -> Objects.equals(u.getUsername(), username)).findFirst().orElse(null); }
        @Override public List<User> listByRole(String role) { return store.stream().filter(u -> Objects.equals(u.getRole(), role)).toList(); }
        @Override public boolean save(User user) { if (user.getId() == null) user.setId((long) (store.size() + 1)); return store.add(user); }
        @Override public boolean updateById(User user) { store.removeIf(u -> Objects.equals(u.getId(), user.getId())); return store.add(user); }
        @Override public boolean removeById(Long id) { return store.removeIf(u -> Objects.equals(u.getId(), id)); }
    }

    private static class InMemoryCenterService implements DistributionCenterService {
        private final List<DistributionCenter> store = new ArrayList<>();
        @Override public List<DistributionCenter> list() { return new ArrayList<>(store); }
        @Override public DistributionCenter getById(Long id) { return store.stream().filter(c -> Objects.equals(c.getId(), id)).findFirst().orElse(null); }
        @Override public List<DistributionCenter> listActive() { return store; }
        @Override public boolean save(DistributionCenter c) { if (c.getId() == null) c.setId((long) (store.size() + 1)); return store.add(c); }
        @Override public boolean updateById(DistributionCenter c) { store.removeIf(x -> Objects.equals(x.getId(), c.getId())); return store.add(c); }
        @Override public boolean removeById(Long id) { return store.removeIf(x -> Objects.equals(x.getId(), id)); }
    }

    private static class InMemoryMerchantService implements MerchantService {
        private final List<Merchant> store = new ArrayList<>();
        @Override public List<Merchant> list() { return new ArrayList<>(store); }
        @Override public Merchant getById(Long id) { return store.stream().filter(m -> Objects.equals(m.getId(), id)).findFirst().orElse(null); }
        @Override public List<Merchant> listByCenterId(Long centerId) { return store; }
        @Override public boolean save(Merchant m) { if (m.getId() == null) m.setId((long) (store.size() + 1)); return store.add(m); }
        @Override public boolean updateById(Merchant m) { store.removeIf(x -> Objects.equals(x.getId(), m.getId())); return store.add(m); }
        @Override public boolean removeById(Long id) { return store.removeIf(x -> Objects.equals(x.getId(), id)); }
    }

    private static class InMemoryProductService implements ProductService {
        private final List<Product> store = new ArrayList<>();
        void clear() { store.clear(); }
        @Override public List<Product> list() { return new ArrayList<>(store); }
        @Override public Product getById(Long id) { return store.stream().filter(p -> Objects.equals(p.getId(), id)).findFirst().orElse(null); }
        @Override public List<Product> listByMerchantId(Long merchantId) { return store; }
        @Override public List<Product> listByCategory(String category) { return store; }
        @Override public boolean save(Product p) { if (p.getId() == null) p.setId((long) (store.size() + 1)); return store.add(p); }
        @Override public boolean updateById(Product p) { store.removeIf(x -> Objects.equals(x.getId(), p.getId())); return store.add(p); }
        @Override public boolean removeById(Long id) { return store.removeIf(x -> Objects.equals(x.getId(), id)); }
    }
}
