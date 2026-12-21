package com.lunaticbaka.backend.controller;

import com.lunaticbaka.backend.auth.RequireRoles;
import com.lunaticbaka.backend.auth.RoleConstants;
import com.lunaticbaka.backend.common.BusinessException;
import com.lunaticbaka.backend.common.Result;
import com.lunaticbaka.backend.storage.JsonFileStorageService;
import com.lunaticbaka.backend.storage.TabularDataExchangeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 数据文件管理与 Excel / CSV 导入导出控制器（仅限管理员操作）
 */
@RestController
@RequestMapping("/api/data")
@RequiredArgsConstructor
@RequireRoles({RoleConstants.ADMIN})
public class DataTransferController {

    private final TabularDataExchangeService tabularService;
    private final JsonFileStorageService fileStorageService;

    @GetMapping("/files")
    public Result<List<Map<String, Object>>> listFiles() {
        return Result.success(fileStorageService.listSnapshotFiles());
    }

    @PostMapping("/sync-files")
    public Result<List<Map<String, Object>>> syncAllToFiles() {
        tabularService.syncAllToFiles();
        return Result.success("已将数据库最新数据同步至本地 JSON 文件", fileStorageService.listSnapshotFiles());
    }

    @GetMapping("/export/csv/{entity}")
    public ResponseEntity<byte[]> exportCsv(@PathVariable String entity) {
        byte[] content = tabularService.exportCsv(entity);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(resolveExportFileName(entity, ".csv"), StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    @GetMapping("/export/excel/{entity}")
    public ResponseEntity<byte[]> exportExcel(@PathVariable String entity) {
        byte[] content = tabularService.exportExcel(entity);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(resolveExportFileName(entity, ".xlsx"), StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    @PostMapping("/import/csv/{entity}")
    public Result<TabularDataExchangeService.ImportSummary> importCsv(
            @PathVariable String entity,
            @RequestParam("file") MultipartFile file
    ) {
        validateUploadedFile(file, ".csv");
        try {
            return Result.success("CSV 导入完成", tabularService.importCsv(entity, file.getInputStream()));
        } catch (IOException ex) {
            throw new BusinessException(400, "读取上传的 CSV 文件失败: " + ex.getMessage());
        }
    }

    @PostMapping("/import/excel/{entity}")
    public Result<TabularDataExchangeService.ImportSummary> importExcel(
            @PathVariable String entity,
            @RequestParam("file") MultipartFile file
    ) {
        validateUploadedFile(file, ".xlsx");
        try {
            return Result.success("Excel 导入完成", tabularService.importExcel(entity, file.getInputStream()));
        } catch (IOException ex) {
            throw new BusinessException(400, "读取上传的 Excel 文件失败: " + ex.getMessage());
        }
    }

    private String resolveExportFileName(String entity, String ext) {
        String key = entity == null ? "" : entity.trim().toLowerCase();
        String moduleName = switch (key) {
            case "users" -> "用户";
            case "products" -> "商品";
            case "centers" -> "配送中心";
            case "merchants" -> "商家";
            default -> key;
        };
        return moduleName + "表" + ext;
    }

    private void validateUploadedFile(MultipartFile file, String expectedExt) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "上传文件不能为空");
        }
        String name = file.getOriginalFilename();
        if (name != null && !name.toLowerCase().endsWith(expectedExt)) {
            throw new BusinessException(400, "文件格式不正确，请上传 " + expectedExt + " 文件");
        }
    }
}
