package com.lunaticbaka.backend.storage;

import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.entity.DistributionCenter;
import com.lunaticbaka.backend.entity.Merchant;
import com.lunaticbaka.backend.entity.Product;
import com.lunaticbaka.backend.entity.User;
import com.lunaticbaka.backend.service.DistributionCenterService;
import com.lunaticbaka.backend.service.MerchantService;
import com.lunaticbaka.backend.service.ProductService;
import com.lunaticbaka.backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Excel (.xlsx) 与 CSV (.csv) 业务数据导入导出服务
 *
 * <p>支持对 users、centers、merchants、products 四大核心实体进行双向表格文件交换：
 * - 导出 CSV 自动添加 UTF-8 BOM，避免 Windows Excel 打开中文乱码；
 * - 导出 Excel 使用 Apache POI 生成带加粗表头的 .xlsx 文件；
 * - 导入时逐行校验空行、非法数值、必填字段，并自动同步写回本地 JSON 数据文件（hybrid 模式）。
 */
@Service
@RequiredArgsConstructor
public class TabularDataExchangeService {

    public record ImportSummary(String entity, String format, int importedCount, int updatedCount, int skippedCount, List<String> errors) {
    }

    private static final List<String> USER_HEADERS = List.of(
            "id", "username", "password", "phone", "role", "address", "coordX", "coordY", "signature", "status", "merchantId");
    private static final List<String> CENTER_HEADERS = List.of(
            "id", "name", "code", "address", "coordX", "coordY", "maxCapacity", "vehicleCount",
            "defaultVehicleLoad", "openTime", "closeTime", "contactPhone", "status");
    private static final List<String> MERCHANT_HEADERS = List.of(
            "id", "centerId", "name", "contactName", "contactPhone", "address", "coordX", "coordY",
            "priorityLevel", "businessHours", "status");
    private static final List<String> PRODUCT_HEADERS = List.of(
            "id", "merchantId", "name", "category", "price", "weight", "volume", "stock",
            "priorityLevel", "description", "status");

    private final UserService userService;
    private final DistributionCenterService centerService;
    private final MerchantService merchantService;
    private final ProductService productService;
    private final JsonFileStorageService fileStorageService;

    // ==================== 导出 ====================

    public byte[] exportCsv(String entity) {
        TablePayload payload = buildExportPayload(entity);
        StringBuilder sb = new StringBuilder();
        // UTF-8 BOM 确保 Excel 直接双击打开中文不乱码
        sb.append('\uFEFF');
        sb.append(toCsvLine(payload.headers())).append("\r\n");
        for (List<String> row : payload.rows()) {
            sb.append(toCsvLine(row)).append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportExcel(String entity) {
        TablePayload payload = buildExportPayload(entity);
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(payload.sheetName());
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < payload.headers().size(); c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(payload.headers().get(c));
                cell.setCellStyle(headerStyle);
            }

            for (int r = 0; r < payload.rows().size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<String> values = payload.rows().get(r);
                for (int c = 0; c < values.size(); c++) {
                    row.createCell(c).setCellValue(values.get(c));
                }
            }
            for (int c = 0; c < payload.headers().size(); c++) {
                sheet.autoSizeColumn(c);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(500, "生成 Excel 文件失败: " + ex.getMessage());
        }
    }

    // ==================== 导入 ====================

    public ImportSummary importCsv(String entity, InputStream inputStream) {
        List<List<String>> rows = readCsvRows(inputStream);
        return applyImportedRows(entity, "CSV", rows);
    }

    public ImportSummary importExcel(String entity, InputStream inputStream) {
        List<List<String>> rows = readExcelRows(inputStream);
        return applyImportedRows(entity, "EXCEL", rows);
    }

    /**
     * 将数据库当前四张核心表全量同步写入本地 backend/data/*.json 文件
     */
    public void syncAllToFiles() {
        fileStorageService.saveUsers(userService.list());
        fileStorageService.saveCenters(centerService.list());
        fileStorageService.saveMerchants(merchantService.list());
        fileStorageService.saveProducts(productService.list());
    }

    // ==================== 内部辅助逻辑 ====================

    private record TablePayload(String sheetName, List<String> headers, List<List<String>> rows) {
    }

    private TablePayload buildExportPayload(String rawEntity) {
        String entity = normalizeEntity(rawEntity);
        List<List<String>> rows = new ArrayList<>();
        return switch (entity) {
            case "users" -> {
                for (User u : userService.list()) {
                    rows.add(List.of(str(u.getId()), str(u.getUsername()), str(u.getPassword()),
                            str(u.getPhone()), str(u.getRole()), str(u.getAddress()),
                            str(u.getCoordX()), str(u.getCoordY()), str(u.getSignature()), str(u.getStatus()),
                            str(u.getMerchantId())));
                }
                yield new TablePayload("users", USER_HEADERS, rows);
            }
            case "centers" -> {
                for (DistributionCenter c : centerService.list()) {
                    rows.add(List.of(str(c.getId()), str(c.getName()), str(c.getCode()), str(c.getAddress()),
                            str(c.getCoordX()), str(c.getCoordY()), str(c.getMaxCapacity()),
                            str(c.getVehicleCount()), str(c.getDefaultVehicleLoad()),
                            str(c.getOpenTime()), str(c.getCloseTime()), str(c.getContactPhone()), str(c.getStatus())));
                }
                yield new TablePayload("centers", CENTER_HEADERS, rows);
            }
            case "merchants" -> {
                for (Merchant m : merchantService.list()) {
                    rows.add(List.of(str(m.getId()), str(m.getCenterId()), str(m.getName()),
                            str(m.getContactName()), str(m.getContactPhone()), str(m.getAddress()),
                            str(m.getCoordX()), str(m.getCoordY()), str(m.getPriorityLevel()),
                            str(m.getBusinessHours()), str(m.getStatus())));
                }
                yield new TablePayload("merchants", MERCHANT_HEADERS, rows);
            }
            case "products" -> {
                for (Product p : productService.list()) {
                    rows.add(List.of(str(p.getId()), str(p.getMerchantId()), str(p.getName()),
                            str(p.getCategory()), str(p.getPrice()), str(p.getWeight()),
                            str(p.getVolume()), str(p.getStock()), str(p.getPriorityLevel()),
                            str(p.getDescription()), str(p.getStatus())));
                }
                yield new TablePayload("products", PRODUCT_HEADERS, rows);
            }
            default -> throw new BusinessException(400, "不支持的数据实体类型: " + rawEntity);
        };
    }

    private ImportSummary applyImportedRows(String rawEntity, String format, List<List<String>> allRows) {
        String entity = normalizeEntity(rawEntity);
        if (allRows.size() <= 1) {
            throw new BusinessException(400, "导入文件为空或仅包含表头行");
        }
        int imported = 0;
        int updated = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (int i = 1; i < allRows.size(); i++) {
            List<String> row = allRows.get(i);
            int lineNo = i + 1;
            if (isBlankRow(row)) {
                skipped++;
                continue;
            }
            try {
                boolean isUpdate = switch (entity) {
                    case "users" -> upsertUser(row, now);
                    case "centers" -> upsertCenter(row, now);
                    case "merchants" -> upsertMerchant(row, now);
                    case "products" -> upsertProduct(row, now);
                    default -> throw new BusinessException(400, "不支持的实体: " + entity);
                };
                if (isUpdate) {
                    updated++;
                } else {
                    imported++;
                }
            } catch (Exception ex) {
                skipped++;
                errors.add("第 " + lineNo + " 行导入失败: " + ex.getMessage());
            }
        }

        // hybrid 模式：导入完成后立即同步写回本地 JSON 数据文件
        switch (entity) {
            case "users" -> fileStorageService.saveUsers(userService.list());
            case "centers" -> fileStorageService.saveCenters(centerService.list());
            case "merchants" -> fileStorageService.saveMerchants(merchantService.list());
            case "products" -> fileStorageService.saveProducts(productService.list());
        }

        return new ImportSummary(entity, format, imported, updated, skipped, errors);
    }

    private boolean upsertUser(List<String> row, LocalDateTime now) {
        String username = requireCell(row, 1, "username");
        String phone = requireCell(row, 3, "phone");
        User existing = userService.getByUsername(username);
        User user = existing != null ? existing : new User();
        user.setUsername(username);
        String pwd = cell(row, 2);
        if (!pwd.isBlank()) {
            user.setPassword(pwd);
        } else if (user.getPassword() == null) {
            user.setPassword("123456");
        }
        user.setPhone(phone);
        user.setRole(defaultIfBlank(cell(row, 4), "CUSTOMER").toUpperCase(Locale.ROOT));
        user.setAddress(cell(row, 5));
        user.setCoordX(parseDoubleNullable(cell(row, 6)));
        user.setCoordY(parseDoubleNullable(cell(row, 7)));
        user.setSignature(cell(row, 8));
        user.setStatus(parseIntOrDefault(cell(row, 9), 1));
        // 关联列追加在末尾，旧版 10 列 CSV/Excel 仍可导入且不会清空已有绑定。
        if (row.size() > 10) {
            user.setMerchantId(parseLongNullable(cell(row, 10)));
        }
        user.setUpdateTime(now);
        if (existing != null) {
            userService.updateById(user);
            return true;
        }
        user.setCreateTime(now);
        userService.save(user);
        return false;
    }

    private boolean upsertCenter(List<String> row, LocalDateTime now) {
        Long id = parseLongNullable(cell(row, 0));
        String name = requireCell(row, 1, "name");
        String address = requireCell(row, 3, "address");
        DistributionCenter existing = id != null ? centerService.getById(id) : null;
        DistributionCenter c = existing != null ? existing : new DistributionCenter();
        c.setName(name);
        c.setCode(cell(row, 2));
        c.setAddress(address);
        c.setCoordX(parseDoubleNullable(cell(row, 4)));
        c.setCoordY(parseDoubleNullable(cell(row, 5)));
        c.setMaxCapacity(parseIntOrDefault(cell(row, 6), 1000));
        c.setVehicleCount(parseIntOrDefault(cell(row, 7), 5));
        c.setDefaultVehicleLoad(parseDoubleOrDefault(cell(row, 8), 100.0));
        c.setOpenTime(defaultIfBlank(cell(row, 9), "08:00"));
        c.setCloseTime(defaultIfBlank(cell(row, 10), "22:00"));
        c.setContactPhone(cell(row, 11));
        c.setStatus(parseIntOrDefault(cell(row, 12), 1));
        c.setUpdateTime(now);
        if (existing != null) {
            centerService.updateById(c);
            return true;
        }
        c.setCreateTime(now);
        centerService.save(c);
        return false;
    }

    private boolean upsertMerchant(List<String> row, LocalDateTime now) {
        Long id = parseLongNullable(cell(row, 0));
        String name = requireCell(row, 2, "name");
        String phone = requireCell(row, 4, "contactPhone");
        String address = requireCell(row, 5, "address");
        Merchant existing = id != null ? merchantService.getById(id) : null;
        Merchant m = existing != null ? existing : new Merchant();
        m.setCenterId(parseLongNullable(cell(row, 1)));
        m.setName(name);
        m.setContactName(cell(row, 3));
        m.setContactPhone(phone);
        m.setAddress(address);
        m.setCoordX(parseDoubleNullable(cell(row, 6)));
        m.setCoordY(parseDoubleNullable(cell(row, 7)));
        m.setPriorityLevel(parseIntOrDefault(cell(row, 8), 1));
        m.setBusinessHours(defaultIfBlank(cell(row, 9), "08:00-21:00"));
        m.setStatus(parseIntOrDefault(cell(row, 10), 1));
        m.setUpdateTime(now);
        if (existing != null) {
            merchantService.updateById(m);
            return true;
        }
        m.setCreateTime(now);
        merchantService.save(m);
        return false;
    }

    private boolean upsertProduct(List<String> row, LocalDateTime now) {
        Long id = parseLongNullable(cell(row, 0));
        Long merchantId = parseLongNullable(requireCell(row, 1, "merchantId"));
        String name = requireCell(row, 2, "name");
        Product existing = id != null ? productService.getById(id) : null;
        Product p = existing != null ? existing : new Product();
        p.setMerchantId(merchantId);
        p.setName(name);
        p.setCategory(cell(row, 3));
        p.setPrice(parseDecimalOrDefault(cell(row, 4), BigDecimal.ZERO));
        p.setWeight(parseDoubleOrDefault(cell(row, 5), 0.5));
        p.setVolume(parseDoubleOrDefault(cell(row, 6), 0.01));
        p.setStock(parseIntOrDefault(cell(row, 7), 0));
        p.setPriorityLevel(parseIntOrDefault(cell(row, 8), 1));
        p.setDescription(cell(row, 9));
        p.setStatus(parseIntOrDefault(cell(row, 10), 1));
        p.setUpdateTime(now);
        if (existing != null) {
            productService.updateById(p);
            return true;
        }
        p.setCreateTime(now);
        productService.save(p);
        return false;
    }

    // ==================== CSV / Excel 解析工具 ====================

    public static List<List<String>> readCsvRows(InputStream inputStream) {
        List<List<String>> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine && !line.isEmpty() && line.charAt(0) == '\uFEFF') {
                    line = line.substring(1);
                }
                firstLine = false;
                rows.add(parseCsvLine(line));
            }
        } catch (IOException ex) {
            throw new BusinessException(400, "读取 CSV 文件失败: " + ex.getMessage());
        }
        return rows;
    }

    public static List<List<String>> readExcelRows(InputStream inputStream) {
        List<List<String>> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            if (workbook.getNumberOfSheets() == 0) {
                return rows;
            }
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(0);
            int colCount = header == null ? 0 : header.getLastCellNum();
            for (int r = 0; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                int maxCols = Math.max(colCount, row.getLastCellNum());
                List<String> values = new ArrayList<>(maxCols);
                for (int c = 0; c < maxCols; c++) {
                    Cell cell = row.getCell(c);
                    values.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
                }
                rows.add(values);
            }
        } catch (IOException ex) {
            throw new BusinessException(400, "解析 Excel (.xlsx) 文件失败: " + ex.getMessage());
        }
        return rows;
    }

    public static String toCsvLine(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            String val = values.get(i) == null ? "" : values.get(i);
            if (val.contains(",") || val.contains("\"") || val.contains("\n") || val.contains("\r")) {
                sb.append('"').append(val.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(val);
            }
        }
        return sb.toString();
    }

    public static List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                result.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        result.add(current.toString().trim());
        return result;
    }

    private static String normalizeEntity(String entity) {
        if (entity == null || entity.isBlank()) {
            throw new BusinessException(400, "必须指定数据实体类型（users/centers/merchants/products）");
        }
        return entity.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isBlankRow(List<String> row) {
        return row.stream().allMatch(s -> s == null || s.isBlank());
    }

    private static String cell(List<String> row, int idx) {
        return idx < row.size() && row.get(idx) != null ? row.get(idx).trim() : "";
    }

    private static String requireCell(List<String> row, int idx, String fieldName) {
        String val = cell(row, idx);
        if (val.isBlank()) {
            throw new IllegalArgumentException("必填字段 " + fieldName + " 不能为空");
        }
        return val;
    }

    private static String str(Object obj) {
        return obj == null ? "" : String.valueOf(obj);
    }

    private static String defaultIfBlank(String val, String fallback) {
        return val == null || val.isBlank() ? fallback : val;
    }

    private static Long parseLongNullable(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        return Long.parseLong(val);
    }

    private static Double parseDoubleNullable(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        return Double.parseDouble(val);
    }

    private static Double parseDoubleOrDefault(String val, double fallback) {
        return (val == null || val.isBlank()) ? fallback : Double.parseDouble(val);
    }

    private static Integer parseIntOrDefault(String val, int fallback) {
        return (val == null || val.isBlank()) ? fallback : Integer.parseInt(val);
    }

    private static BigDecimal parseDecimalOrDefault(String val, BigDecimal fallback) {
        return (val == null || val.isBlank()) ? fallback : new BigDecimal(val);
    }
}
