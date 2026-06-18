package com.dochub;

import com.dochub.api.dto.ApiResponse;
import com.dochub.api.dto.GenerateRequest;
import com.dochub.api.dto.GenerateResponse;
import com.dochub.api.dto.TaskStatusResponse;
import com.dochub.api.dto.TemplateDetailResponse;
import com.dochub.infrastructure.pdf.GotenbergPdfConverter;
import com.dochub.infrastructure.persistence.entity.TenantEntity;
import com.dochub.infrastructure.persistence.repository.TenantRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 端到端集成测试。
 * 使用随机端口启动完整 Spring 容器，验证核心业务流程。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class EndToEndIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    /** 租户 A 的 API Key */
    private static final String TENANT_A_KEY = "dk_tenant_a_key";
    /** 租户 B 的 API Key */
    private static final String TENANT_B_KEY = "dk_tenant_b_key";

    /**
     * Mock GotenbergConverter，避免依赖外部 Gotenberg 服务。
     * PDF 转换直接返回输入数据的简化版本。
     */
    @TestConfiguration
    static class MockGotenbergConfig {

        @Bean
        @Primary
        public GotenbergPdfConverter gotenbergPdfConverter() {
            return new GotenbergPdfConverter(
                    new com.dochub.infrastructure.pdf.GotenbergProperties()) {
                @Override
                public byte[] convertToPdf(byte[] documentData, String fileName, String sourceFormat) {
                    // 模拟 PDF 转换成功，返回假 PDF 数据
                    return "%PDF-1.4 mock-pdf-content".getBytes();
                }
            };
        }
    }

    @BeforeEach
    void setUp() {
        // 初始化测试租户数据
        if (tenantRepository.count() == 0) {
            TenantEntity tenantA = new TenantEntity();
            tenantA.setId("tenant_a");
            tenantA.setName("租户A");
            tenantA.setApiKey(TENANT_A_KEY);
            tenantA.setActive(true);
            tenantRepository.save(tenantA);

            TenantEntity tenantB = new TenantEntity();
            tenantB.setId("tenant_b");
            tenantB.setName("租户B");
            tenantB.setApiKey(TENANT_B_KEY);
            tenantB.setActive(true);
            tenantRepository.save(tenantB);
        }
    }

    // ==================== 测试场景 ====================

    @Test
    @DisplayName("上传模板 → 同步生成 → 返回 URL")
    void shouldUploadTemplateAndGenerate() {
        // 1. 上传模板
        TemplateDetailResponse template = uploadWordTemplate(TENANT_A_KEY, "集成测试模板");
        assertThat(template.getId()).isNotBlank();
        assertThat(template.getName()).isEqualTo("集成测试模板");
        assertThat(template.getType()).isEqualTo("word");
        assertThat(template.getSchemaJson()).isNotBlank();

        // 2. 同步生成文档
        GenerateRequest generateRequest = new GenerateRequest();
        generateRequest.setTemplateId(template.getId());
        generateRequest.setOutputFormat("docx");
        generateRequest.setDataJson(Map.of("name", "张三", "amount", 10000));
        generateRequest.setAsync(false);

        ResponseEntity<String> genResponse = restTemplate.exchange(
                "/api/v1/generate",
                HttpMethod.POST,
                withApiKey(new HttpEntity<>(generateRequest, jsonHeaders()), TENANT_A_KEY),
                String.class);

        assertThat(genResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        ApiResponse<GenerateResponse> genBody = parseApiResponse(genResponse.getBody(), GenerateResponse.class);
        assertThat(genBody.getCode()).isEqualTo(200);
        assertThat(genBody.getData().getFileUrl()).isNotNull();
        assertThat(genBody.getData().getFileSize()).isGreaterThan(0);
    }

    @Test
    @DisplayName("上传模板 → 异步生成 → 查询任务状态")
    void shouldAsyncGenerateAndQueryTask() throws InterruptedException {
        // 1. 上传模板
        TemplateDetailResponse template = uploadWordTemplate(TENANT_A_KEY, "异步测试模板");

        // 2. 异步生成
        GenerateRequest generateRequest = new GenerateRequest();
        generateRequest.setTemplateId(template.getId());
        generateRequest.setOutputFormat("docx");
        generateRequest.setDataJson(Map.of("name", "李四", "amount", 5000));
        generateRequest.setAsync(true);

        ResponseEntity<String> genResponse = restTemplate.exchange(
                "/api/v1/generate",
                HttpMethod.POST,
                withApiKey(new HttpEntity<>(generateRequest, jsonHeaders()), TENANT_A_KEY),
                String.class);

        assertThat(genResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        ApiResponse<GenerateResponse> genBody = parseApiResponse(genResponse.getBody(), GenerateResponse.class);
        assertThat(genBody.getCode()).isEqualTo(200);
        String taskId = genBody.getData().getTaskId();
        assertThat(taskId).isNotBlank();

        // 3. 等待异步任务完成（最多等 5 秒）
        TaskStatusResponse status = waitForTaskCompletion(taskId, TENANT_A_KEY, 5000);
        assertThat(status.getStatus()).isIn("SUCCESS", "FAILED");
    }

    @Test
    @DisplayName("无效 API Key 返回 401")
    void shouldRejectInvalidApiKey() {
        // 无 API Key
        ResponseEntity<String> response1 = restTemplate.getForEntity(
                "/api/v1/templates", String.class);
        assertThat(response1.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // 无效 API Key
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-API-Key", "invalid-key-12345");
        HttpEntity<Void> request = new HttpEntity<>(headers);

        ResponseEntity<String> response2 = restTemplate.exchange(
                "/api/v1/templates", HttpMethod.GET, request, String.class);
        assertThat(response2.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("租户 A 无法访问租户 B 的模板")
    void shouldRejectCrossTenantAccess() {
        // 1. 租户 A 上传模板
        TemplateDetailResponse templateA = uploadWordTemplate(TENANT_A_KEY, "租户A模板");
        assertThat(templateA.getId()).isNotBlank();

        // 2. 租户 B 尝试访问租户 A 的模板 → 404
        HttpHeaders headersB = new HttpHeaders();
        headersB.set("X-API-Key", TENANT_B_KEY);
        HttpEntity<Void> requestB = new HttpEntity<>(headersB);

        ResponseEntity<String> responseB = restTemplate.exchange(
                "/api/v1/templates/" + templateA.getId(),
                HttpMethod.GET, requestB, String.class);

        assertThat(responseB.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ApiResponse<?> bodyB = parseApiResponse(responseB.getBody(), Object.class);
        assertThat(bodyB.getCode()).isEqualTo(404);
    }

    @Test
    @DisplayName("校验失败返回字段级错误")
    void shouldReturnFieldLevelErrors() {
        // 1. 上传模板
        TemplateDetailResponse template = uploadWordTemplate(TENANT_A_KEY, "校验测试模板");

        // 2. 发送不符合 Schema 的数据（Schema 要求 name 为 string，发送数字类型或不发必填字段）
        GenerateRequest generateRequest = new GenerateRequest();
        generateRequest.setTemplateId(template.getId());
        generateRequest.setOutputFormat("docx");
        // 发送空数据，触发 Schema 校验失败
        generateRequest.setDataJson(Map.of());
        generateRequest.setAsync(false);

        ResponseEntity<String> genResponse = restTemplate.exchange(
                "/api/v1/generate",
                HttpMethod.POST,
                withApiKey(new HttpEntity<>(generateRequest, jsonHeaders()), TENANT_A_KEY),
                String.class);

        // 校验失败应返回 400，包含字段级错误
        assertThat(genResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ApiResponse<?> body = parseApiResponse(genResponse.getBody(), Object.class);
        assertThat(body.getCode()).isEqualTo(400);
        // 字段级错误列表应非空
        assertThat(body.getErrors()).isNotNull();
        assertThat(body.getErrors()).isNotEmpty();
        // 每个错误应包含 field 和 message
        assertThat(body.getErrors().get(0).getField()).isNotBlank();
        assertThat(body.getErrors().get(0).getMessage()).isNotBlank();
    }

    @Test
    @DisplayName("Swagger UI 可访问")
    void shouldAccessSwaggerUi() {
        // Swagger UI 页面应可访问（白名单路径，无需认证）
        ResponseEntity<String> response = restTemplate.getForEntity(
                "/swagger-ui.html", String.class);

        // 应重定向到 swagger-ui/index.html，返回 3xx 或 200
        assertThat(response.getStatusCode().value()).isIn(200, 301, 302, 303, 307, 308);
    }

    // ==================== 辅助方法 ====================

    /**
     * 上传 Word 模板。
     * 使用 TestRestTemplate 发送 multipart/form-data 请求。
     */
    private TemplateDetailResponse uploadWordTemplate(String apiKey, String templateName) {
        byte[] docxBytes = createMinimalDocx();

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-API-Key", apiKey);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        MultiValueMap<String, Object> formData = new LinkedMultiValueMap<>();
        formData.add("file", new ByteArrayResource(docxBytes) {
            @Override
            public String getFilename() {
                return "template.docx";
            }
        });
        formData.add("name", templateName);
        formData.add("type", "word");

        HttpEntity<MultiValueMap<String, Object>> requestEntity =
                new HttpEntity<>(formData, headers);

        ResponseEntity<String> response = restTemplate.exchange(
                "/api/v1/templates",
                HttpMethod.POST,
                requestEntity,
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ApiResponse<TemplateDetailResponse> body =
                parseApiResponse(response.getBody(), TemplateDetailResponse.class);
        assertThat(body.getCode()).isEqualTo(200);
        return body.getData();
    }

    /**
     * 创建最简 docx 字节。
     * 直接返回包含占位符的模板文件，确保上传后 Schema 提取能识别占位符。
     */
    private byte[] createMinimalDocx() {
        return buildDocxWithPlaceholders();
    }

    /**
     * 构建包含占位符的 docx 文件字节。
     * 使用 Apache POI 创建一个包含 {{name}} 和 {{amount}} 占位符的 Word 文档。
     */
    private byte[] buildDocxWithPlaceholders() {
        try (org.apache.poi.xwpf.usermodel.XWPFDocument document =
                     new org.apache.poi.xwpf.usermodel.XWPFDocument()) {
            org.apache.poi.xwpf.usermodel.XWPFParagraph paragraph = document.createParagraph();
            org.apache.poi.xwpf.usermodel.XWPFRun run = paragraph.createRun();
            run.setText("姓名：{{name}}，金额：{{amount}}");

            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            document.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("创建测试 docx 失败", e);
        }
    }

    /**
     * 等待异步任务完成。
     */
    private TaskStatusResponse waitForTaskCompletion(String taskId, String apiKey, long timeoutMs)
            throws InterruptedException {
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < timeoutMs) {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-API-Key", apiKey);
            HttpEntity<Void> request = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    "/api/v1/tasks/" + taskId,
                    HttpMethod.GET, request, String.class);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            ApiResponse<TaskStatusResponse> body =
                    parseApiResponse(response.getBody(), TaskStatusResponse.class);

            if ("SUCCESS".equals(body.getData().getStatus()) ||
                    "FAILED".equals(body.getData().getStatus())) {
                return body.getData();
            }

            Thread.sleep(200);
        }
        throw new AssertionError("异步任务超时未完成: taskId=" + taskId);
    }

    /**
     * 为请求添加 API Key 头。
     */
    private <T> HttpEntity<T> withApiKey(HttpEntity<T> entity, String apiKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(entity.getHeaders());
        headers.set("X-API-Key", apiKey);
        return new HttpEntity<>(entity.getBody(), headers);
    }

    /**
     * 创建 JSON 请求头。
     */
    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    /**
     * 解析 ApiResponse JSON。
     */
    @SuppressWarnings("unchecked")
    private <T> ApiResponse<T> parseApiResponse(String json, Class<T> dataType) {
        try {
            com.fasterxml.jackson.databind.JavaType type = objectMapper.getTypeFactory()
                    .constructParametricType(ApiResponse.class, dataType);
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new RuntimeException("解析响应失败: " + json, e);
        }
    }
}
