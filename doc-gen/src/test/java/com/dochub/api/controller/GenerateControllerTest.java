package com.dochub.api.controller;

import com.dochub.api.dto.ApiResponse;
import com.dochub.api.dto.GenerateRequest;
import com.dochub.api.dto.GenerateResponse;
import com.dochub.api.dto.TaskStatusResponse;
import com.dochub.application.task.AsyncDocumentGenerator;
import com.dochub.application.DocumentGenerationService;
import com.dochub.domain.template.RenderResult;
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
import com.dochub.infrastructure.security.SecurityProperties;
import com.dochub.infrastructure.storage.DocumentStorage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * GenerateController 单元测试。
 */
class GenerateControllerTest {

    private DocumentGenerationService generationService;
    private DocTaskRepository docTaskRepository;
    private TemplateMetaRepository templateMetaRepository;
    private DocumentStorage documentStorage;
    private AsyncDocumentGenerator asyncDocumentGenerator;
    private ObjectMapper objectMapper;
    private ContentSanitizer contentSanitizer;
    private PathTraversalGuard pathTraversalGuard;
    private FileSizeValidator fileSizeValidator;
    private HashIntegrityService hashIntegrityService;
    private AuditLogger auditLogger;
    private GenerateController controller;

    @BeforeEach
    void setUp() {
        generationService = mock(DocumentGenerationService.class);
        docTaskRepository = mock(DocTaskRepository.class);
        templateMetaRepository = mock(TemplateMetaRepository.class);
        documentStorage = mock(DocumentStorage.class);
        asyncDocumentGenerator = mock(AsyncDocumentGenerator.class);
        objectMapper = new ObjectMapper();
        contentSanitizer = new ContentSanitizer();
        pathTraversalGuard = new PathTraversalGuard();
        SecurityProperties securityProperties = new SecurityProperties();
        fileSizeValidator = new FileSizeValidator(securityProperties);
        hashIntegrityService = new HashIntegrityService(securityProperties);
        auditLogger = mock(AuditLogger.class);

        controller = new GenerateController(
                generationService, docTaskRepository, templateMetaRepository,
                documentStorage, asyncDocumentGenerator, objectMapper,
                contentSanitizer, pathTraversalGuard, fileSizeValidator,
                hashIntegrityService, auditLogger);

        // 设置租户上下文
        TenantContext.setTenantId("tenant-001");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("同步生成返回文件 URL")
    void shouldReturnFileUrlWhenSyncGenerate() {
        // Given: 准备请求和模板
        GenerateRequest request = new GenerateRequest();
        request.setTemplateId("tpl-001");
        request.setOutputFormat("docx");
        request.setDataJson(Map.of("name", "测试"));
        request.setAsync(false);

        TemplateMetaEntity templateMeta = createTemplateMeta();
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(templateMeta));
        when(documentStorage.load(anyString())).thenReturn("模板数据".getBytes());
        when(generationService.generate(any())).thenReturn(
                new RenderResult("生成结果".getBytes(), "docx", "测试文档_20240101.docx"));
        when(documentStorage.store(anyString(), anyString(), any(byte[].class)))
                .thenReturn("generated/测试文档_20240101.docx");
        when(documentStorage.getPresignedUrl(anyString()))
                .thenReturn("http://localhost:9000/generated/测试文档_20240101.docx");

        // When: 同步生成
        ResponseEntity<ApiResponse<GenerateResponse>> response = controller.generate(request);

        // Then: 返回文件 URL
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getFileUrl()).contains("http://localhost:9000");
        assertThat(response.getBody().getData().getFileSize()).isEqualTo((long) "生成结果".getBytes().length);
        assertThat(response.getBody().getData().getTaskId()).isNull();
    }

    @Test
    @DisplayName("异步生成返回 task_id")
    void shouldReturnTaskIdWhenAsyncGenerate() {
        // Given: 准备异步请求
        GenerateRequest request = new GenerateRequest();
        request.setTemplateId("tpl-001");
        request.setOutputFormat("pdf");
        request.setDataJson(Map.of("name", "测试"));
        request.setAsync(true);

        TemplateMetaEntity templateMeta = createTemplateMeta();
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(templateMeta));
        when(docTaskRepository.save(any(DocTaskEntity.class))).thenAnswer(invocation -> {
            DocTaskEntity task = invocation.getArgument(0);
            return task;
        });

        // When: 异步生成
        ResponseEntity<ApiResponse<GenerateResponse>> response = controller.generate(request);

        // Then: 返回 task_id
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTaskId()).isNotBlank();
        assertThat(response.getBody().getData().getFileUrl()).isNull();
        assertThat(response.getBody().getData().getFileSize()).isNull();

        // 验证异步任务已提交
        verify(asyncDocumentGenerator).generateAsync(anyString());
    }

    @Test
    @DisplayName("任务查询返回正确状态")
    void shouldReturnCorrectStatusWhenQueryTask() {
        // Given: 创建一个成功的任务
        DocTaskEntity task = new DocTaskEntity();
        task.setId("task-001");
        task.setTenantId("tenant-001");
        task.setTemplateId("tpl-001");
        task.setOutputFormat("docx");
        task.setStatus("SUCCESS");
        task.setProgress(100);
        task.setResultPath("generated/测试文档.docx");

        when(docTaskRepository.findByIdAndTenantId("task-001", "tenant-001"))
                .thenReturn(Optional.of(task));
        when(documentStorage.getPresignedUrl("generated/测试文档.docx"))
                .thenReturn("http://localhost:9000/generated/测试文档.docx");

        // When: 查询任务状态
        ResponseEntity<ApiResponse<TaskStatusResponse>> response = controller.getTaskStatus("task-001");

        // Then: 返回正确状态
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getTaskId()).isEqualTo("task-001");
        assertThat(response.getBody().getData().getStatus()).isEqualTo("SUCCESS");
        assertThat(response.getBody().getData().getProgress()).isEqualTo(100);
        assertThat(response.getBody().getData().getFileUrl()).contains("http://localhost:9000");
        assertThat(response.getBody().getData().getErrorMessage()).isNull();
    }

    @Test
    @DisplayName("无效 template_id 抛出 TemplateNotFoundException")
    void shouldThrowWhenTemplateNotFound() {
        // Given: 模板不存在
        GenerateRequest request = new GenerateRequest();
        request.setTemplateId("nonexistent");
        request.setOutputFormat("docx");
        request.setDataJson(Map.of());
        request.setAsync(false);

        when(templateMetaRepository.findByIdAndTenantId("nonexistent", "tenant-001"))
                .thenReturn(Optional.empty());

        // When/Then: 抛出 TemplateNotFoundException（由 GlobalExceptionHandler 统一处理为 404）
        assertThatThrownBy(() -> controller.generate(request))
                .isInstanceOf(com.dochub.domain.exception.TemplateNotFoundException.class);
    }

    @Test
    @DisplayName("查询不存在的任务抛出 TemplateNotFoundException")
    void shouldThrowWhenTaskNotFound() {
        // Given: 任务不存在
        when(docTaskRepository.findByIdAndTenantId("nonexistent", "tenant-001"))
                .thenReturn(Optional.empty());

        // When/Then: 抛出 TemplateNotFoundException（由 GlobalExceptionHandler 统一处理为 404）
        assertThatThrownBy(() -> controller.getTaskStatus("nonexistent"))
                .isInstanceOf(com.dochub.domain.exception.TemplateNotFoundException.class);
    }

    @Test
    @DisplayName("失败任务查询返回错误信息")
    void shouldReturnErrorMessageWhenTaskFailed() {
        // Given: 创建一个失败的任务
        DocTaskEntity task = new DocTaskEntity();
        task.setId("task-failed");
        task.setTenantId("tenant-001");
        task.setTemplateId("tpl-001");
        task.setOutputFormat("docx");
        task.setStatus("FAILED");
        task.setProgress(50);
        task.setErrorMessage("模板渲染失败");

        when(docTaskRepository.findByIdAndTenantId("task-failed", "tenant-001"))
                .thenReturn(Optional.of(task));

        // When: 查询任务状态
        ResponseEntity<ApiResponse<TaskStatusResponse>> response = controller.getTaskStatus("task-failed");

        // Then: 返回错误信息
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getData().getErrorMessage()).isEqualTo("模板渲染失败");
        assertThat(response.getBody().getData().getFileUrl()).isNull();
    }

    /**
     * 创建测试用模板元数据。
     */
    private TemplateMetaEntity createTemplateMeta() {
        TemplateMetaEntity entity = new TemplateMetaEntity();
        entity.setId("tpl-001");
        entity.setTenantId("tenant-001");
        entity.setName("测试模板");
        entity.setType("word");
        entity.setFilePath("templates/tpl-001.docx");
        entity.setSchemaJson("{\"type\":\"object\"}");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        return entity;
    }
}
