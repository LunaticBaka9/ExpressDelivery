package com.lunaticbaka.backend.storage;

import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.entity.RoadEdge;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.entity.Waybill;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地结构化数据文件（JSON）持久化服务
 *
 * <p>配合 MySQL 构成 hybrid 双轨持久化架构：
 * 1) 启动时读取 backend/data/*.json 初始化缺失表数据；
 * 2) 运行过程中发生写操作或导入操作时，通过“写临时文件 + 原子重命名”同步落盘，防止断电或异常导致文件损坏。
 */
@Service
public class JsonFileStorageService {

    public static final String USERS_FILE = "users.json";
    public static final String CENTERS_FILE = "centers.json";
    public static final String MERCHANTS_FILE = "merchants.json";
    public static final String PRODUCTS_FILE = "products.json";
    public static final String ROADS_FILE = "roads.json";
    public static final String WAYBILLS_FILE = "waybills.json";

    private final Path dataDir;
    private final ObjectMapper objectMapper;

    public JsonFileStorageService(@Value("${storage.data-dir:./data}") String dataDir) {
        this.dataDir = resolveDataDir(dataDir);
        this.objectMapper = JsonMapper.builder()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .build();
    }

    /**
     * 兼容在 backend/ 目录或项目根目录（如 IDEA 默认工作目录）启动：
     * 若相对路径 ./data 不存在但 ./backend/data 存在，则自动定位到 ./backend/data。
     */
    private static Path resolveDataDir(String configuredDir) {
        Path raw = Path.of(configuredDir);
        if (!raw.isAbsolute()) {
            Path direct = raw.toAbsolutePath().normalize();
            if (!Files.exists(direct)) {
                Path underBackend = Path.of("backend").resolve(raw).toAbsolutePath().normalize();
                if (Files.exists(underBackend)) {
                    return underBackend;
                }
            }
            return direct;
        }
        return raw.normalize();
    }

    public Path getDataDir() {
        return dataDir;
    }

    public synchronized <T> void writeList(String filename, List<T> records) {
        try {
            Files.createDirectories(dataDir);
            Path target = dataDir.resolve(filename);
            Path temp = dataDir.resolve(filename + ".tmp");
            List<T> safeList = records == null ? Collections.emptyList() : records;
            objectMapper.writeValue(temp.toFile(), safeList);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | JacksonException ex) {
            throw new BusinessException(500, "写入数据文件失败 (" + filename + "): " + ex.getMessage());
        }
    }

    public synchronized <T> List<T> readList(String filename, TypeReference<List<T>> typeRef) {
        Path target = dataDir.resolve(filename);
        if (!Files.exists(target)) {
            return new ArrayList<>();
        }
        try {
            if (Files.size(target) == 0) {
                throw new BusinessException(500, "数据文件为空或已损坏 (" + filename + ")，已停止加载且不会覆盖原文件");
            }
            List<T> loaded = objectMapper.readValue(target.toFile(), typeRef);
            if (loaded == null) {
                throw new BusinessException(500, "数据文件内容为 null 或已损坏 (" + filename + ")，已停止加载且不会覆盖原文件");
            }
            return loaded;
        } catch (IOException | JacksonException ex) {
            throw new BusinessException(500, "读取数据文件失败 (" + filename + "): " + ex.getMessage());
        }
    }

    public List<User> loadUsers() {
        return readList(USERS_FILE, new TypeReference<>() {});
    }

    public void saveUsers(List<User> users) {
        writeList(USERS_FILE, users);
    }

    public List<DistributionCenter> loadCenters() {
        return readList(CENTERS_FILE, new TypeReference<>() {});
    }

    public void saveCenters(List<DistributionCenter> centers) {
        writeList(CENTERS_FILE, centers);
    }

    public List<Merchant> loadMerchants() {
        return readList(MERCHANTS_FILE, new TypeReference<>() {});
    }

    public void saveMerchants(List<Merchant> merchants) {
        writeList(MERCHANTS_FILE, merchants);
    }

    public List<Product> loadProducts() {
        return readList(PRODUCTS_FILE, new TypeReference<>() {});
    }

    public void saveProducts(List<Product> products) {
        writeList(PRODUCTS_FILE, products);
    }

    public List<RoadEdge> loadRoads() {
        return readList(ROADS_FILE, new TypeReference<>() {});
    }

    public void saveRoads(List<RoadEdge> roads) {
        writeList(ROADS_FILE, roads);
    }

    public List<Waybill> loadWaybills() {
        return readList(WAYBILLS_FILE, new TypeReference<>() {});
    }

    public void saveWaybills(List<Waybill> waybills) {
        writeList(WAYBILLS_FILE, waybills);
    }

    /**
     * 查看当前数据目录下所有 JSON 快照文件的元信息（用于前端展示与答辩验证）
     */
    public List<Map<String, Object>> listSnapshotFiles() {
        List<String> files = List.of(USERS_FILE, CENTERS_FILE, MERCHANTS_FILE, PRODUCTS_FILE, ROADS_FILE, WAYBILLS_FILE);
        List<Map<String, Object>> result = new ArrayList<>();
        for (String name : files) {
            Path p = dataDir.resolve(name);
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("fileName", name);
            info.put("exists", Files.exists(p));
            if (Files.exists(p)) {
                try {
                    info.put("sizeBytes", Files.size(p));
                    info.put("lastModified", Instant.ofEpochMilli(Files.getLastModifiedTime(p).toMillis()).toString());
                } catch (IOException ex) {
                    info.put("sizeBytes", -1);
                }
            } else {
                info.put("sizeBytes", 0);
                info.put("lastModified", null);
            }
            result.add(info);
        }
        return result;
    }
}
