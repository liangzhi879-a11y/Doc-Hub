package com.dochub.application.task;

import com.dochub.application.DocumentGenerationService;
import com.dochub.domain.template.RenderResult;
import com.dochub.domain.tenant.TenantContext;
import com.dochub.infrastructure.persistence.entity.DocTaskEntity;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.DocTaskRepository;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.storage.DocumentStorage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * AsyncDocumentGenerator 单元测试。
 */
class AsyncDocumentGeneratorTest {

    private DocumentGenerationService generationService;
    private DocTaskRepository docTaskRepository;
    private DocumentStorage documentStorage;
    private TemplateMetaRepository templateMetaRepository;
    private ObjectMapper objectMapper;
    private AsyncDocumentGenerator generator;

    @BeforeEach
    void setUp() {
        generationService = mock(DocumentGenerationService.class);
        docTaskRepository = mock(DocTaskRepository.class);
        documentStorage = mock(DocumentStorage.class);
        templateMetaRepository = mock(TemplateMetaRepository.class);
        objectMapper = new ObjectMapper();

        generator = new AsyncDocumentGenerator(
                generationService, docTaskRepository, documentStorage,
                templateMetaRepository, objectMapper);

        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("异步生成成功流程")
    void shouldGenerateSuccessfully() {
        // Given: 准备任务和模板
        DocTaskEntity task = createTask();
        TemplateMetaEntity templateMeta = createTemplateMeta();

        when(docTaskRepository.findById("task-001")).thenReturn(Optional.of(task));
        when(docTaskRepository.save(any(DocTaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(templateMeta));
        when(documentStorage.load(anyString())).thenReturn("模板数据".getBytes());
        when(generationService.generate(any())).thenReturn(
                new RenderResult("生成结果".getBytes(), "docx", "测试文档.docx"));
        when(documentStorage.store(anyString(), anyString(), any(byte[].class)))
                .thenReturn("generated/测试文档.docx");

        // When: 执行异步生成
        generator.generateAsync("task-001");

        // Then: 验证任务状态更新流程
        // 至少调用了 3 次 save：PROCESSING、progress=50、SUCCESS
        verify(docTaskRepository, atLeast(3)).save(any(DocTaskEntity.class));

        // 验证最终状态为 SUCCESS
        verify(docTaskRepository, atLeastOnce()).save(argThat(t ->
                "SUCCESS".equals(t.getStatus()) && t.getProgress() == 100
                        && t.getResultPath() != null));

        // 验证租户上下文已清理
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    @DisplayName("异步生成失败重试一次后成功")
    void shouldRetryAndSucceedAfterFirstFailure() {
        // Given: 首次生成失败，重试成功
        DocTaskEntity task = createTask();
        TemplateMetaEntity templateMeta = createTemplateMeta();

        when(docTaskRepository.findById("task-001")).thenReturn(Optional.of(task));
        when(docTaskRepository.save(any(DocTaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(templateMeta));
        when(documentStorage.load(anyString())).thenReturn("模板数据".getBytes());

        // 首次失败，重试成功
        when(generationService.generate(any()))
                .thenThrow(new RuntimeException("首次生成失败"))
                .thenReturn(new RenderResult("生成结果".getBytes(), "docx", "测试文档.docx"));
        when(documentStorage.store(anyString(), anyString(), any(byte[].class)))
                .thenReturn("generated/测试文档.docx");

        // When: 执行异步生成
        generator.generateAsync("task-001");

        // Then: 重试成功，最终状态为 SUCCESS
        verify(generationService, times(2)).generate(any());
        verify(docTaskRepository, atLeastOnce()).save(argThat(t ->
                "SUCCESS".equals(t.getStatus())));
    }

    @Test
    @DisplayName("异步生成重试仍失败则标记为 FAILED")
    void shouldMarkFailedWhenRetryAlsoFails() {
        // Given: 两次生成均失败
        DocTaskEntity task = createTask();
        TemplateMetaEntity templateMeta = createTemplateMeta();

        when(docTaskRepository.findById("task-001")).thenReturn(Optional.of(task));
        when(docTaskRepository.save(any(DocTaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(templateMeta));
        when(documentStorage.load(anyString())).thenReturn("模板数据".getBytes());

        // 两次均失败
        when(generationService.generate(any()))
                .thenThrow(new RuntimeException("生成失败"));

        // When: 执行异步生成
        generator.generateAsync("task-001");

        // Then: 最终状态为 FAILED，错误信息已记录
        verify(generationService, times(2)).generate(any());
        verify(docTaskRepository, atLeastOnce()).save(argThat(t ->
                "FAILED".equals(t.getStatus()) && t.getErrorMessage() != null));
    }

    @Test
    @DisplayName("任务不存在时直接返回")
    void shouldReturnEarlyWhenTaskNotFound() {
        // Given: 任务不存在
        when(docTaskRepository.findById("nonexistent")).thenReturn(Optional.empty());

        // When: 执行异步生成
        generator.generateAsync("nonexistent");

        // Then: 不调用生成服务
        verify(generationService, never()).generate(any());
    }

    @Test
    @DisplayName("异步生成完成后租户上下文已清理")
    void shouldClearTenantContextAfterGeneration() {
        // Given
        DocTaskEntity task = createTask();
        TemplateMetaEntity templateMeta = createTemplateMeta();

        when(docTaskRepository.findById("task-001")).thenReturn(Optional.of(task));
        when(docTaskRepository.save(any(DocTaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(templateMeta));
        when(documentStorage.load(anyString())).thenReturn("模板数据".getBytes());
        when(generationService.generate(any())).thenReturn(
                new RenderResult("生成结果".getBytes(), "docx", "测试文档.docx"));
        when(documentStorage.store(anyString(), anyString(), any(byte[].class)))
                .thenReturn("generated/测试文档.docx");

        // When
        generator.generateAsync("task-001");

        // Then: 租户上下文已清理
        assertThat(TenantContext.getTenantId()).isNull();
    }

    /**
     * 创建测试用任务实体。
     */
    private DocTaskEntity createTask() {
        DocTaskEntity task = new DocTaskEntity();
        task.setId("task-001");
        task.setTenantId("tenant-001");
        task.setTemplateId("tpl-001");
        task.setOutputFormat("docx");
        task.setStatus("PENDING");
        task.setProgress(0);
        try {
            task.setDataJson(new ObjectMapper().writeValueAsString(Map.of("name", "测试")));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return task;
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
