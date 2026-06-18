package com.dochub.api.controller;

import com.dochub.api.dto.ApiResponse;
import com.dochub.api.dto.EditorPreviewRequest;
import com.dochub.api.dto.EditorSaveRequest;
import com.dochub.application.editor.EditorService;
import com.dochub.domain.editor.EditorConfig;
import com.dochub.domain.tenant.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 模板编辑器控制器。
 * 提供编辑器配置加载、样式保存、预览生成等接口。
 */
@RestController
@RequestMapping("/api/v1/editor")
@Tag(name = "模板编辑器", description = "在线模板编辑器接口")
public class EditorController {

    private static final Logger log = LoggerFactory.getLogger(EditorController.class);

    private final EditorService editorService;

    public EditorController(EditorService editorService) {
        this.editorService = editorService;
    }

    @GetMapping("/config/{templateId}")
    @Operation(summary = "获取编辑器配置", description = "返回模板的可编辑区域与当前样式")
    public ResponseEntity<ApiResponse<EditorConfig>> getConfig(
            @Parameter(description = "模板唯一标识", required = true)
            @PathVariable String templateId) {
        String tenantId = TenantContext.getTenantId();
        log.debug("获取编辑器配置: templateId={}, tenantId={}", templateId, tenantId);

        EditorConfig config = editorService.getConfig(templateId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(config));
    }

    @PostMapping("/save")
    @Operation(summary = "保存编辑结果", description = "回写模板样式，保留占位符不变，刷新缓存")
    public ResponseEntity<ApiResponse<Map<String, Object>>> save(
            @RequestBody EditorSaveRequest request) {
        String tenantId = TenantContext.getTenantId();
        log.info("编辑器保存: templateId={}, strategy={}, tenantId={}",
                request.getTemplateId(), request.getSaveStrategy(), tenantId);

        var entity = editorService.save(
                request.getTemplateId(), tenantId,
                request.getEdits(), request.getSaveStrategy());

        Map<String, Object> result = Map.of(
                "templateId", entity.getId(),
                "version", entity.getVersion(),
                "name", entity.getName() != null ? entity.getName() : ""
        );

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/preview")
    @Operation(summary = "预览生成效果", description = "使用演示数据生成 PDF 预览")
    public ResponseEntity<ApiResponse<Map<String, String>>> preview(
            @RequestBody EditorPreviewRequest request) {
        String tenantId = TenantContext.getTenantId();
        log.info("编辑器预览: templateId={}, tenantId={}", request.getTemplateId(), tenantId);

        String downloadUrl = editorService.preview(
                request.getTemplateId(), tenantId, request.getEdits());

        Map<String, String> result = Map.of("downloadUrl", downloadUrl);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
