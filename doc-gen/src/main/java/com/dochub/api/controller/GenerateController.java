package com.dochub.api.controller;

import com.dochub.api.dto.ApiResponse;
import com.dochub.api.dto.GenerateRequest;
import com.dochub.api.dto.GenerateResponse;
import com.dochub.api.dto.TaskStatusResponse;
import com.dochub.application.task.AsyncDocumentGenerator;
import com.dochub.application.DocumentGenerationService;
import com.dochub.domain.exception.TemplateNotFoundException;
import com.dochub.domain.template.RenderRequest;
import com.dochub.domain.template.RenderResult;
import com.dochub.domain.template.TemplateDescriptor;
import com.dochub.domain.tenant.TenantContext;
import com.dochub.infrastructure.observability.AuditLogger;
import com.dochub.infrastructure.persistence.entity.DocTaskEntity;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.DocTaskRepository;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.security.ContentSanitizer;
import com.dochub.infrastructure.security.FileSizeValidator;
import com.dochub.infrastructure.security.HashIntegrityService;
import com.dochub.infrastructure.security.PathTraversalGuard;
import com.dochub.infrastructure.storage.DocumentStorage;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/**
 * 文档生成控制器。
 * 提供同步/异步文档生成及任务状态查询接口。
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "文档生成", description = "同步/异步生成文档及任务状态查询")
public class GenerateController {

    private static final Logger log = LoggerFactory.getLogger(GenerateController.class);

    private final DocumentGenerationService generationService;
    private final DocTaskRepository docTaskRepository;
    private final TemplateMetaRepository templateMetaRepository;
    private final DocumentStorage documentStorage;
    private final AsyncDocumentGenerator asyncDocumentGenerator;
    private final ObjectMapper objectMapper;
    private final ContentSanitizer contentSanitizer;
    private final PathTraversalGuard pathTraversalGuard;
    private final FileSizeValidator fileSizeValidator;
    private final HashIntegrityService hashIntegrityService;
    private final AuditLogger auditLogger;

    public GenerateController(DocumentGenerationService generationService,
                              DocTaskRepository docTaskRepository,
                              TemplateMetaRepository templateMetaRepository,
                              DocumentStorage documentStorage,
                              AsyncDocumentGenerator asyncDocumentGenerator,
                              ObjectMapper objectMapper,
                              ContentSanitizer contentSanitizer,
                              PathTraversalGuard pathTraversalGuard,
                              FileSizeValidator fileSizeValidator,
                              HashIntegrityService hashIntegrityService,
                              AuditLogger auditLogger) {
        this.generationService = generationService;
        this.docTaskRepository = docTaskRepository;
        this.templateMetaRepository = templateMetaRepository;
        this.documentStorage = documentStorage;
        this.asyncDocumentGenerator = asyncDocumentGenerator;
        this.objectMapper = objectMapper;
        this.contentSanitizer = contentSanitizer;
        this.pathTraversalGuard = pathTraversalGuard;
        this.fileSizeValidator = fileSizeValidator;
        this.hashIntegrityService = hashIntegrityService;
        this.auditLogger = auditLogger;
    }

    /**
     * 生成文档。
     * <p>
     * 同步模式（async=false）：直接生成文档，存储产物，返回预签名 URL。
     * 异步模式（async=true）：创建任务记录，提交到线程池，返回 task_id。
     */
    @PostMapping("/generate")
    @Operation(summary = "生成文档", description = "同步或异步生成文档，同步模式返回文件 URL，异步模式返回任务标识")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "生成成功或任务已提交"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "请求参数无效或数据校验失败"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "模板不存在"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "渲染失败"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502", description = "PDF 转换失败"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    public ResponseEntity<ApiResponse<GenerateResponse>> generate(
            @Parameter(description = "文档生成请求", required = true)
            @RequestBody GenerateRequest request) {
        String tenantId = TenantContext.getTenantId();
        log.info("收到文档生成请求 [templateId={}, outputFormat={}, async={}, tenantId={}]",
                request.getTemplateId(), request.getOutputFormat(), request.getAsync(), tenantId);

        // 查找模板元数据
        TemplateMetaEntity templateMeta = templateMetaRepository
                .findByIdAndTenantId(request.getTemplateId(), tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + request.getTemplateId()));

        if (Boolean.TRUE.equals(request.getAsync())) {
            // 异步生成：创建任务记录，提交到线程池
            return handleAsyncGenerate(request, templateMeta, tenantId);
        } else {
            // 同步生成：直接调用生成服务
            return handleSyncGenerate(request, templateMeta, tenantId);
        }
    }

    /**
     * 查询任务状态。
     */
    @GetMapping("/tasks/{taskId}")
    @Operation(summary = "查询任务状态", description = "根据任务标识查询生成任务的状态、进度和结果")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "任务不存在"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "未认证")
    })
    public ResponseEntity<ApiResponse<TaskStatusResponse>> getTaskStatus(
            @Parameter(description = "任务唯一标识", required = true, example = "task-001")
            @PathVariable String taskId) {
        String tenantId = TenantContext.getTenantId();
        log.debug("查询任务状态 [taskId={}, tenantId={}]", taskId, tenantId);

        DocTaskEntity task = docTaskRepository.findByIdAndTenantId(taskId, tenantId)
                .orElseThrow(() -> new TemplateNotFoundException("任务不存在: " + taskId));

        // 构建响应
        TaskStatusResponse response = new TaskStatusResponse();
        response.setTaskId(task.getId());
        response.setStatus(task.getStatus());
        response.setProgress(task.getProgress());
        response.setErrorMessage(task.getErrorMessage());

        // 成功时返回预签名 URL
        if ("SUCCESS".equals(task.getStatus()) && task.getResultPath() != null) {
            String presignedUrl = documentStorage.getPresignedUrl(task.getResultPath());
            response.setFileUrl(presignedUrl);
        }

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * 处理同步生成请求。
     */
    private ResponseEntity<ApiResponse<GenerateResponse>> handleSyncGenerate(GenerateRequest request,
                                                                TemplateMetaEntity templateMeta,
                                                                String tenantId) {
        long startTime = System.nanoTime();
        // 加载模板文件数据
        byte[] templateData = documentStorage.load(templateMeta.getFilePath());

        // 安全校验：净化输入数据
        Map<String, Object> sanitizedData = contentSanitizer.sanitize(request.getDataJson());

        // 构建渲染请求
        TemplateDescriptor descriptor = toTemplateDescriptor(templateMeta);
        RenderRequest renderRequest = new RenderRequest(
                descriptor, templateData, sanitizedData, request.getOutputFormat());

        // 执行生成（异常由 GlobalExceptionHandler 统一处理）
        RenderResult result = generationService.generate(renderRequest);

        // 安全校验：产物大小限制
        fileSizeValidator.validateOutputSize(result.getOutputData().length);
        // 哈希存证（可选）
        String hash = hashIntegrityService.computeHash(result.getOutputData());
        if (hash != null) {
            log.info("文档哈希存证 [hash={}, templateId={}, tenantId={}]", hash, request.getTemplateId(), tenantId);
        }

        // 存储产物（路径含租户 ID 以通过下载校验）
        String resultPath = documentStorage.store(
                "generated/" + tenantId, result.getFileName(), result.getOutputData());

        // 获取预签名 URL
        String presignedUrl = documentStorage.getPresignedUrl(resultPath);

        log.info("同步生成完成 [templateId={}, fileName={}, size={}, tenantId={}]",
                request.getTemplateId(), result.getFileName(),
                result.getOutputData().length, tenantId);

        auditLogger.logGenerate(tenantId, request.getTemplateId(), request.getOutputFormat(),
                Duration.ofNanos(System.nanoTime() - startTime).toMillis(), true, null);

        // 构建下载 URL（本地存储时通过 /api/v1/files/download 下载）
        String downloadUrl = "/api/v1/files/download?path=" +
                Base64.getUrlEncoder().encodeToString(resultPath.getBytes());

        return ResponseEntity.ok(ApiResponse.success(
                GenerateResponse.syncSuccess(presignedUrl, downloadUrl, (long) result.getOutputData().length)));
    }

    /**
     * 处理异步生成请求。
     */
    private ResponseEntity<ApiResponse<GenerateResponse>> handleAsyncGenerate(GenerateRequest request,
                                                                 TemplateMetaEntity templateMeta,
                                                                 String tenantId) {
        // 创建任务记录
        DocTaskEntity task = new DocTaskEntity();
        task.setId(UUID.randomUUID().toString());
        task.setTenantId(tenantId);
        task.setTemplateId(request.getTemplateId());
        task.setOutputFormat(request.getOutputFormat());
        task.setStatus("PENDING");
        task.setProgress(0);

        // 序列化渲染数据
        try {
            task.setDataJson(objectMapper.writeValueAsString(request.getDataJson()));
        } catch (JsonProcessingException e) {
            log.error("序列化渲染数据失败 [templateId={}, tenantId={}]",
                    request.getTemplateId(), tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "序列化渲染数据失败"));
        }

        docTaskRepository.save(task);

        // 提交异步任务
        asyncDocumentGenerator.generateAsync(task.getId());

        log.info("异步任务已提交 [taskId={}, templateId={}, tenantId={}]",
                task.getId(), request.getTemplateId(), tenantId);

        return ResponseEntity.ok(ApiResponse.success(GenerateResponse.asyncSubmitted(task.getId())));
    }

    /**
     * 下载生成的文件。
     * <p>
     * 通过 Base64 编码的文件路径下载本地存储的产物。
     */
    @GetMapping("/files/download")
    @Operation(summary = "下载生成文件", description = "通过本地存储路径下载已生成的文档文件")
    public ResponseEntity<byte[]> downloadFile(@RequestParam("path") String encodedPath) {
        String tenantId = TenantContext.getTenantId();
        String filePath = new String(Base64.getUrlDecoder().decode(encodedPath));

        // 安全校验：路径遍历防护
        pathTraversalGuard.validate(filePath);

        // 验证路径属于当前租户
        if (!filePath.contains("/" + tenantId + "/")) {
            log.warn("跨租户文件访问尝试 [tenantId={}, path={}]", tenantId, filePath);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        byte[] data = documentStorage.load(filePath);

        // 推断 Content-Type
        String contentType = "application/octet-stream";
        if (filePath.endsWith(".pdf")) contentType = MediaType.APPLICATION_PDF_VALUE;
        else if (filePath.endsWith(".docx")) contentType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        else if (filePath.endsWith(".xlsx")) contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

        String fileName = filePath.substring(filePath.lastIndexOf('/') + 1);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header("Content-Disposition", "attachment; filename=\"" + fileName + "\"")
                .body(data);
    }

    /**
     * 将模板元数据实体转为领域描述符。
     */
    private TemplateDescriptor toTemplateDescriptor(TemplateMetaEntity entity) {
        return new TemplateDescriptor(
                entity.getId(),
                entity.getName(),
                entity.getType(),
                null,
                entity.getSchemaJson(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
