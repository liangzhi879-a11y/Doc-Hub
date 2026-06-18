package com.dochub.api.controller;

import com.dochub.application.TemplateCacheService;
import com.dochub.domain.template.JsonSchemaResult;
import com.dochub.domain.template.TemplateEngine;
import com.dochub.domain.template.TemplateEngineRegistry;
import com.dochub.domain.tenant.TenantContext;
import com.dochub.infrastructure.observability.AuditLogger;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.security.ContentSanitizer;
import com.dochub.infrastructure.security.FileSizeValidator;
import com.dochub.infrastructure.security.SecurityProperties;
import com.dochub.infrastructure.storage.DocumentStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TemplateController 单元测试。
 * 使用 Mockito 纯单元测试，无需启动 Spring 容器。
 */
class TemplateControllerTest {

    private TemplateMetaRepository templateMetaRepository;
    private TemplateEngineRegistry templateEngineRegistry;
    private DocumentStorage documentStorage;
    private TemplateCacheService templateCacheService;
    private FileSizeValidator fileSizeValidator;
    private ContentSanitizer contentSanitizer;
    private AuditLogger auditLogger;
    private TemplateEngine templateEngine;
    private TemplateController controller;

    private TemplateMetaEntity sampleEntity;

    @BeforeEach
    void setUp() {
        templateMetaRepository = mock(TemplateMetaRepository.class);
        templateEngineRegistry = mock(TemplateEngineRegistry.class);
        documentStorage = mock(DocumentStorage.class);
        templateCacheService = mock(TemplateCacheService.class);
        fileSizeValidator = new FileSizeValidator(createSecurityProperties());
        contentSanitizer = new ContentSanitizer();
        auditLogger = mock(AuditLogger.class);
        templateEngine = mock(TemplateEngine.class);

        controller = new TemplateController(
                templateMetaRepository, templateEngineRegistry,
                documentStorage, templateCacheService,
                fileSizeValidator, contentSanitizer, auditLogger);

        sampleEntity = new TemplateMetaEntity();
        sampleEntity.setId("tpl-001");
        sampleEntity.setTenantId("tenant-001");
        sampleEntity.setName("劳动合同模板");
        sampleEntity.setType("word");
        sampleEntity.setVersion(1);
        sampleEntity.setFilePath("templates/tenant-001/word/tpl-001.docx");
        sampleEntity.setSchemaJson("{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}");
        sampleEntity.setCreatedAt(LocalDateTime.now());
        sampleEntity.setUpdatedAt(LocalDateTime.now());

        // 设置租户上下文
        TenantContext.setTenantId("tenant-001");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("上传模板成功")
    void shouldUploadTemplateSuccessfully() throws Exception {
        // 准备模拟数据
        MockMultipartFile file = new MockMultipartFile(
                "file", "template.docx", "application/octet-stream", "test-data".getBytes());

        when(templateEngineRegistry.getEngine("word")).thenReturn(templateEngine);
        when(templateEngine.extractSchema(any(byte[].class)))
                .thenReturn(new JsonSchemaResult("{\"type\":\"object\"}", Collections.emptyList()));
        when(documentStorage.store(anyString(), anyString(), any(byte[].class)))
                .thenReturn("templates/tenant-001/word/tpl-new.docx");
        when(templateMetaRepository.save(any(TemplateMetaEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = controller.uploadTemplate(file, "测试模板", "word");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(templateMetaRepository).save(any(TemplateMetaEntity.class));
    }

    @Test
    @DisplayName("列表查询模板")
    void shouldListTemplates() {
        when(templateMetaRepository.findByTenantId("tenant-001"))
                .thenReturn(List.of(sampleEntity));

        ResponseEntity<?> response = controller.listTemplates(null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("列表查询模板（按类型过滤）")
    void shouldListTemplatesWithTypeFilter() {
        when(templateMetaRepository.findByTenantIdAndType("tenant-001", "word"))
                .thenReturn(List.of(sampleEntity));

        ResponseEntity<?> response = controller.listTemplates("word");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("获取模板详情")
    void shouldGetTemplateDetail() {
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(sampleEntity));

        ResponseEntity<?> response = controller.getTemplate("tpl-001");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("模板不存在返回 404")
    void shouldReturn404WhenTemplateNotFound() {
        when(templateMetaRepository.findByIdAndTenantId("not-exist", "tenant-001"))
                .thenReturn(Optional.empty());

        try {
            controller.getTemplate("not-exist");
            assertThat(false).isTrue(); // 不应到达此处
        } catch (com.dochub.domain.exception.TemplateNotFoundException e) {
            assertThat(e.getErrorCode()).isEqualTo("TEMPLATE_NOT_FOUND");
        }
    }

    @Test
    @DisplayName("删除模板")
    void shouldDeleteTemplate() {
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(sampleEntity));
        doNothing().when(documentStorage).delete(anyString());
        doNothing().when(templateCacheService).evictTemplateData(anyString());
        doNothing().when(templateMetaRepository).deleteByIdAndTenantId(anyString(), anyString());

        ResponseEntity<?> response = controller.deleteTemplate("tpl-001");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(documentStorage).delete(sampleEntity.getFilePath());
        verify(templateCacheService).evictTemplateData("tpl-001");
        verify(templateMetaRepository).deleteByIdAndTenantId("tpl-001", "tenant-001");
    }

    @Test
    @DisplayName("复制模板")
    void shouldCopyTemplate() {
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(sampleEntity));
        when(documentStorage.load(sampleEntity.getFilePath()))
                .thenReturn("test-data".getBytes());
        when(documentStorage.store(anyString(), anyString(), any(byte[].class)))
                .thenReturn("templates/tenant-001/word/tpl-copy.docx");
        when(templateMetaRepository.save(any(TemplateMetaEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = controller.copyTemplate("tpl-001");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(templateMetaRepository).save(any(TemplateMetaEntity.class));
    }

    @Test
    @DisplayName("获取模板 Schema")
    void shouldGetTemplateSchema() {
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-001"))
                .thenReturn(Optional.of(sampleEntity));

        ResponseEntity<?> response = controller.getTemplateSchema("tpl-001");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("获取模板选项列表")
    void shouldGetTemplateOptions() {
        when(templateMetaRepository.findByTenantId("tenant-001"))
                .thenReturn(List.of(sampleEntity));

        ResponseEntity<?> response = controller.getTemplateOptions(null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("获取模板选项列表（按类型过滤）")
    void shouldGetTemplateOptionsWithTypeFilter() {
        when(templateMetaRepository.findByTenantIdAndType("tenant-001", "excel"))
                .thenReturn(Collections.emptyList());

        ResponseEntity<?> response = controller.getTemplateOptions("excel");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("租户隔离验证：不同租户查不到模板")
    void shouldEnforceTenantIsolation() {
        // 切换到另一个租户
        TenantContext.setTenantId("tenant-002");
        when(templateMetaRepository.findByIdAndTenantId("tpl-001", "tenant-002"))
                .thenReturn(Optional.empty());

        try {
            controller.getTemplate("tpl-001");
            assertThat(false).isTrue(); // 不应到达此处
        } catch (com.dochub.domain.exception.TemplateNotFoundException e) {
            assertThat(e.getErrorCode()).isEqualTo("TEMPLATE_NOT_FOUND");
        }
    }

    /**
     * 创建测试用安全配置属性。
     */
    private SecurityProperties createSecurityProperties() {
        SecurityProperties properties = new SecurityProperties();
        return properties;
    }
}
