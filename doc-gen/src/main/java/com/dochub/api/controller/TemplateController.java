package com.dochub.api.controller;

import com.dochub.api.dto.ApiResponse;
import com.dochub.api.dto.TemplateDetailResponse;
import com.dochub.api.dto.TemplateListResponse;
import com.dochub.api.dto.TemplateOption;
import com.dochub.application.TemplateCacheService;
import com.dochub.domain.exception.TemplateNotFoundException;
import com.dochub.domain.tenant.TenantContext;
import com.dochub.domain.template.JsonSchemaResult;
import com.dochub.domain.template.TemplateEngine;
import com.dochub.domain.template.TemplateEngineRegistry;
import com.dochub.infrastructure.observability.AuditLogger;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.security.ContentSanitizer;
import com.dochub.infrastructure.security.FileSizeValidator;
import com.dochub.infrastructure.storage.DocumentStorage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * 模板管理控制器。
 * 提供模板上传、查询、删除、复制、Schema 获取、选项列表等操作。
 */
@RestController
@RequestMapping("/api/v1/templates")
@Tag(name = "模板管理", description = "模板上传、查询、删除、复制等操作")
public class TemplateController {

    private static final Logger log = LoggerFactory.getLogger(TemplateController.class);

    private final TemplateMetaRepository templateMetaRepository;
    private final TemplateEngineRegistry templateEngineRegistry;
    private final DocumentStorage documentStorage;
    private final TemplateCacheService templateCacheService;
    private final FileSizeValidator fileSizeValidator;
    private final ContentSanitizer contentSanitizer;
    private final AuditLogger auditLogger;

    public TemplateController(TemplateMetaRepository templateMetaRepository,
                              TemplateEngineRegistry templateEngineRegistry,
                              DocumentStorage documentStorage,
                              TemplateCacheService templateCacheService,
                              FileSizeValidator fileSizeValidator,
                              ContentSanitizer contentSanitizer,
                              AuditLogger auditLogger) {
        this.templateMetaRepository = templateMetaRepository;
        this.templateEngineRegistry = templateEngineRegistry;
        this.documentStorage = documentStorage;
        this.templateCacheService = templateCacheService;
        this.fileSizeValidator = fileSizeValidator;
        this.contentSanitizer = contentSanitizer;
        this.auditLogger = auditLogger;
    }

    /**
     * 上传模板。
     * 接收模板文件和元数据，存储文件、提取 Schema、保存元数据。
     */
    @Operation(summary = "上传模板", description = "上传模板文件并提取 Schema，返回模板详情")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "模板上传成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "请求参数无效或模板引擎不支持"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<ApiResponse<TemplateDetailResponse>> uploadTemplate(
            @Parameter(description = "模板文件", required = true)
            @RequestPart("file") MultipartFile file,
            @Parameter(description = "模板名称", required = true, example = "劳动合同模板")
            @RequestPart("name") String name,
            @Parameter(description = "模板类型：word / excel", required = true, example = "word")
            @RequestPart("type") String type) throws IOException {

        String tenantId = TenantContext.getTenantId();
        log.info("上传模板: name={}, type={}, tenantId={}", name, type, tenantId);

        // 1. 读取文件字节
        byte[] fileData = file.getBytes();

        // 安全校验：文件大小
        fileSizeValidator.validateTemplateSize(fileData.length);
        // 安全校验：模板名净化
        name = contentSanitizer.sanitize(name);

        // 2. 使用 TemplateEngineRegistry 提取 Schema
        TemplateEngine engine = templateEngineRegistry.getEngine(type);
        JsonSchemaResult schemaResult = engine.extractSchema(fileData);
        String schemaJson = schemaResult.getSchemaJson();

        // 3. 存储文件到 DocumentStorage
        String templateId = UUID.randomUUID().toString();
        String extension = getExtension(type);
        String directory = "templates/" + tenantId + "/" + type;
        String fileName = templateId + "." + extension;
        String filePath = documentStorage.store(directory, fileName, fileData);

        // 4. 保存元数据到 TemplateMetaEntity
        TemplateMetaEntity entity = new TemplateMetaEntity();
        entity.setId(templateId);
        entity.setTenantId(tenantId);
        entity.setName(name);
        entity.setType(type);
        entity.setVersion(1);
        entity.setFilePath(filePath);
        entity.setSchemaJson(schemaJson);
        templateMetaRepository.save(entity);

        auditLogger.logTemplateUpload(tenantId, templateId, name, type, fileData.length);

        log.info("模板上传成功: id={}, filePath={}", templateId, filePath);

        // 5. 返回模板详情
        TemplateDetailResponse response = toDetailResponse(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    /**
     * 列表查询模板。
     * 按租户 ID 过滤，可选按类型过滤。
     */
    @Operation(summary = "列表查询模板", description = "按租户过滤，可选按类型过滤，返回模板列表")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    @GetMapping
    public ResponseEntity<ApiResponse<TemplateListResponse>> listTemplates(
            @Parameter(description = "模板类型过滤（word/excel）")
            @RequestParam(value = "type", required = false) String type) {

        String tenantId = TenantContext.getTenantId();
        log.debug("查询模板列表: tenantId={}, type={}", tenantId, type);

        List<TemplateMetaEntity> entities;
        if (type != null && !type.isBlank()) {
            entities = templateMetaRepository.findByTenantIdAndType(tenantId, type);
        } else {
            entities = templateMetaRepository.findByTenantId(tenantId);
        }

        List<TemplateDetailResponse> details = entities.stream()
                .map(this::toDetailResponse)
                .toList();

        TemplateListResponse listResponse = new TemplateListResponse(details, details.size());
        return ResponseEntity.ok(ApiResponse.success(listResponse));
    }

    /**
     * 获取模板详情。
     * 按 ID + 租户 ID 查询，找不到返回 404。
     */
    @Operation(summary = "获取模板详情", description = "按 ID 获取模板详情，需租户隔离")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "模板不存在"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TemplateDetailResponse>> getTemplate(
            @Parameter(description = "模板唯一标识", required = true, example = "tpl-001")
            @PathVariable String id) {

        String tenantId = TenantContext.getTenantId();
        log.debug("查询模板详情: id={}, tenantId={}", id, tenantId);

        TemplateMetaEntity entity = templateMetaRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + id));

        TemplateDetailResponse response = toDetailResponse(entity);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * 删除模板。
     * 按 ID + 租户 ID 删除，同时删除存储中的文件。
     */
    @Operation(summary = "删除模板", description = "删除模板文件和元数据，需租户隔离")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "删除成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "模板不存在"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(
            @Parameter(description = "模板唯一标识", required = true, example = "tpl-001")
            @PathVariable String id) {

        String tenantId = TenantContext.getTenantId();
        log.info("删除模板: id={}, tenantId={}", id, tenantId);

        TemplateMetaEntity entity = templateMetaRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + id));

        // 删除存储中的文件
        documentStorage.delete(entity.getFilePath());
        // 清除缓存
        templateCacheService.evictTemplateData(id);
        // 删除元数据
        templateMetaRepository.deleteByIdAndTenantId(id, tenantId);

        auditLogger.logTemplateDelete(tenantId, id);

        log.info("模板删除成功: id={}", id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    /**
     * 复制模板。
     * 复制模板文件和元数据，新名称加"（副本）"后缀。
     */
    @Operation(summary = "复制模板", description = "复制模板文件和元数据，新名称加（副本）后缀")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "复制成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "源模板不存在"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    @PostMapping("/{id}/copy")
    public ResponseEntity<ApiResponse<TemplateDetailResponse>> copyTemplate(
            @Parameter(description = "源模板唯一标识", required = true, example = "tpl-001")
            @PathVariable String id) {

        String tenantId = TenantContext.getTenantId();
        log.info("复制模板: sourceId={}, tenantId={}", id, tenantId);

        TemplateMetaEntity source = templateMetaRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + id));

        // 读取源模板文件
        byte[] fileData = documentStorage.load(source.getFilePath());

        // 生成新模板
        String newId = UUID.randomUUID().toString();
        String extension = getExtension(source.getType());
        String directory = "templates/" + tenantId + "/" + source.getType();
        String fileName = newId + "." + extension;
        String newFilePath = documentStorage.store(directory, fileName, fileData);

        // 保存新元数据
        TemplateMetaEntity newEntity = new TemplateMetaEntity();
        newEntity.setId(newId);
        newEntity.setTenantId(tenantId);
        newEntity.setName(source.getName() + "（副本）");
        newEntity.setType(source.getType());
        newEntity.setVersion(1);
        newEntity.setFilePath(newFilePath);
        newEntity.setSchemaJson(source.getSchemaJson());
        templateMetaRepository.save(newEntity);

        log.info("模板复制成功: newId={}", newId);

        TemplateDetailResponse response = toDetailResponse(newEntity);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    /**
     * 获取模板 JSON Schema。
     */
    @Operation(summary = "获取模板 Schema", description = "返回模板的 JSON Schema，用于前端表单渲染")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "获取成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "模板不存在"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    @GetMapping("/{id}/schema")
    public ResponseEntity<ApiResponse<String>> getTemplateSchema(
            @Parameter(description = "模板唯一标识", required = true, example = "tpl-001")
            @PathVariable String id) {

        String tenantId = TenantContext.getTenantId();
        log.debug("获取模板 Schema: id={}, tenantId={}", id, tenantId);

        TemplateMetaEntity entity = templateMetaRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + id));

        return ResponseEntity.ok(ApiResponse.success(entity.getSchemaJson()));
    }

    /**
     * 获取模板选项列表（给 Dify 等外部系统使用）。
     * 可选按类型过滤，返回 [{value, label}] 格式。
     */
    @Operation(summary = "获取模板选项列表", description = "返回模板选项，供 Dify 等外部系统使用，可选按类型过滤")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "获取成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    @GetMapping("/options")
    public ResponseEntity<ApiResponse<List<TemplateOption>>> getTemplateOptions(
            @Parameter(description = "模板类型过滤（word/excel）")
            @RequestParam(value = "type", required = false) String type) {

        String tenantId = TenantContext.getTenantId();
        log.debug("获取模板选项: tenantId={}, type={}", tenantId, type);

        List<TemplateMetaEntity> entities;
        if (type != null && !type.isBlank()) {
            entities = templateMetaRepository.findByTenantIdAndType(tenantId, type);
        } else {
            entities = templateMetaRepository.findByTenantId(tenantId);
        }

        List<TemplateOption> options = entities.stream()
                .map(e -> new TemplateOption(e.getId(), e.getName()))
                .toList();

        return ResponseEntity.ok(ApiResponse.success(options));
    }

    /**
     * 根据模板类型获取文件扩展名。
     */
    private String getExtension(String type) {
        return switch (type) {
            case "word" -> "docx";
            case "excel" -> "xlsx";
            default -> "bin";
        };
    }

    /**
     * 将实体转为详情响应 DTO。
     */
    private TemplateDetailResponse toDetailResponse(TemplateMetaEntity entity) {
        return new TemplateDetailResponse(
                entity.getId(),
                entity.getName(),
                entity.getType(),
                entity.getVersion(),
                entity.getSchemaJson(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
