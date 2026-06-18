package com.dochub.application;

import com.alibaba.excel.EasyExcel;
import com.dochub.domain.exception.SchemaValidationException;
import com.dochub.domain.template.RenderRequest;
import com.dochub.domain.template.RenderResult;
import com.dochub.domain.template.TemplateDescriptor;
import com.dochub.domain.template.TemplateEngine;
import com.dochub.domain.template.TemplateEngineRegistry;
import com.dochub.infrastructure.observability.DocumentGenerationMetrics;
import com.dochub.infrastructure.pdf.GotenbergPdfConverter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * DocumentGenerationService 端到端集成测试。
 * <p>
 * 验证完整的文档生成编排流程：模板创建 → Schema 提取 → 数据校验 → 渲染 → 返回结果。
 * GotenbergPdfConverter 使用 mock，避免依赖外部服务。
 */
class DocumentGenerationServiceTest {

    /**
     * 创建含 {{name}} 占位符的 Word 模板字节数组。
     */
    private byte[] createWordTemplate() throws Exception {
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph para = doc.createParagraph();
            XWPFRun run = para.createRun();
            run.setText("合同编号：{{contractNo}}，甲方：{{partyA}}，金额：{{amount}}");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 创建含 {.field} 占位符的 Excel 模板字节数组。
     * 使用 Apache POI 直接创建 .xlsx 文件，确保模板格式正确。
     */
    private byte[] createExcelTemplate() throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            Row headerRow = sheet.createRow(0);
            headerRow.createCell(0).setCellValue("客户名称");
            headerRow.createCell(1).setCellValue("金额");
            Row dataRow = sheet.createRow(1);
            dataRow.createCell(0).setCellValue("{.customerName}");
            dataRow.createCell(1).setCellValue("{.amount}");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 创建 TemplateEngineRegistry，注册真实的 Word 和 Excel 引擎。
     */
    private TemplateEngineRegistry createRegistry() {
        // 构造空的 RenderFunction ObjectProvider
        ObjectProvider<com.dochub.domain.template.RenderFunction> emptyFunctionProvider =
                new ObjectProvider<>() {
                    @Override public com.dochub.domain.template.RenderFunction getObject() { return null; }
                    @Override public com.dochub.domain.template.RenderFunction getObject(Object... args) { return null; }
                    @Override public com.dochub.domain.template.RenderFunction getIfAvailable() { return null; }
                    @Override public com.dochub.domain.template.RenderFunction getIfUnique() { return null; }
                    @Override public Iterator<com.dochub.domain.template.RenderFunction> iterator() { return Collections.<com.dochub.domain.template.RenderFunction>emptyList().iterator(); }
                    @Override public Stream<com.dochub.domain.template.RenderFunction> orderedStream() { return Stream.empty(); }
                };

        com.dochub.infrastructure.engine.function.RenderFunctionResolver resolver =
                mock(com.dochub.infrastructure.engine.function.RenderFunctionResolver.class);

        TemplateEngine wordEngine = new com.dochub.infrastructure.engine.word.WordTemplateEngine(
                emptyFunctionProvider, resolver);
        TemplateEngine excelEngine = new com.dochub.infrastructure.engine.excel.ExcelTemplateEngine();

        ObjectProvider<TemplateEngine> engineProvider = new ObjectProvider<>() {
            @Override public TemplateEngine getObject() { return wordEngine; }
            @Override public TemplateEngine getObject(Object... args) { return wordEngine; }
            @Override public TemplateEngine getIfAvailable() { return wordEngine; }
            @Override public TemplateEngine getIfUnique() { return null; }
            @Override public Iterator<TemplateEngine> iterator() { return List.of(wordEngine, excelEngine).iterator(); }
            @Override public Stream<TemplateEngine> orderedStream() { return Stream.of(wordEngine, excelEngine); }
        };

        return new TemplateEngineRegistry(engineProvider);
    }

    /**
     * 创建 mock 的 GotenbergPdfConverter。
     */
    private GotenbergPdfConverter createMockPdfConverter() {
        GotenbergPdfConverter converter = mock(GotenbergPdfConverter.class);
        // 模拟 PDF 转换返回假数据
        when(converter.convertToPdf(any(byte[].class), anyString(), anyString()))
                .thenReturn(new byte[]{0x25, 0x50, 0x44, 0x46}); // %PDF 头
        return converter;
    }

    /**
     * 创建 DocumentGenerationMetrics 实例（使用 SimpleMeterRegistry）。
     */
    private DocumentGenerationMetrics createMetrics() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Counter errorsCounter = Counter.builder("doc.generate.errors")
                .register(registry);
        AtomicLong cacheSizeGauge = new AtomicLong(0);
        return new DocumentGenerationMetrics(registry, errorsCounter, cacheSizeGauge);
    }

    @Test
    @DisplayName("端到端：Word 模板 → 提取 Schema → 校验数据 → 渲染 → 返回结果")
    void shouldGenerateWordDocument() throws Exception {
        // Given: 准备 Word 模板和数据
        TemplateEngineRegistry registry = createRegistry();
        SchemaValidator validator = new SchemaValidator();
        GotenbergPdfConverter pdfConverter = createMockPdfConverter();
        DocumentGenerationService service = new DocumentGenerationService(registry, validator, Optional.of(pdfConverter), createMetrics());

        byte[] templateData = createWordTemplate();

        // 先提取 Schema
        com.dochub.domain.template.JsonSchemaResult schemaResult =
                registry.getEngine("word").extractSchema(templateData);
        String schemaJson = schemaResult.getSchemaJson();

        // 构造符合 Schema 的数据
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("contractNo", "HT-2024-001");
        data.put("partyA", "甲方公司");
        data.put("amount", 50000);

        TemplateDescriptor descriptor = new TemplateDescriptor(
                "tpl-001", "销售合同", "word", "contract",
                schemaJson, LocalDateTime.now(), LocalDateTime.now());

        RenderRequest request = new RenderRequest(descriptor, templateData, data, "docx");

        // When: 执行生成
        RenderResult result = service.generate(request);

        // Then: 验证结果
        assertThat(result).isNotNull();
        assertThat(result.getOutputData()).isNotEmpty();
        assertThat(result.getOutputFormat()).isEqualTo("docx");
        assertThat(result.getFileName()).contains("销售合同");
        assertThat(result.getFileName()).endsWith(".docx");

        // 验证渲染后的文档包含实际数据
        try (XWPFDocument renderedDoc = new XWPFDocument(
                new java.io.ByteArrayInputStream(result.getOutputData()))) {
            String fullText = renderedDoc.getParagraphs().stream()
                    .map(p -> p.getText())
                    .reduce("", (a, b) -> a + b);
            assertThat(fullText).contains("HT-2024-001");
            assertThat(fullText).contains("甲方公司");
            assertThat(fullText).doesNotContain("{{contractNo}}");
            assertThat(fullText).doesNotContain("{{partyA}}");
        }
    }

    @Test
    @DisplayName("端到端：Excel 模板 → 渲染 → 返回结果")
    void shouldGenerateExcelDocument() throws Exception {
        // Given
        TemplateEngineRegistry registry = createRegistry();
        SchemaValidator validator = new SchemaValidator();
        GotenbergPdfConverter pdfConverter = createMockPdfConverter();
        DocumentGenerationService service = new DocumentGenerationService(registry, validator, Optional.of(pdfConverter), createMetrics());

        byte[] templateData = createExcelTemplate();

        // 提取 Schema
        com.dochub.domain.template.JsonSchemaResult schemaResult =
                registry.getEngine("excel").extractSchema(templateData);
        String schemaJson = schemaResult.getSchemaJson();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("customerName", "测试公司");
        data.put("amount", 9999.99);

        TemplateDescriptor descriptor = new TemplateDescriptor(
                "tpl-002", "报价单", "excel", "quote",
                schemaJson, LocalDateTime.now(), LocalDateTime.now());

        RenderRequest request = new RenderRequest(descriptor, templateData, data, "xlsx");

        // When
        RenderResult result = service.generate(request);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getOutputData()).isNotEmpty();
        assertThat(result.getOutputFormat()).isEqualTo("xlsx");
        assertThat(result.getFileName()).contains("报价单");
        assertThat(result.getFileName()).endsWith(".xlsx");
    }

    @Test
    @DisplayName("数据校验失败时抛出 SchemaValidationException")
    void shouldValidateAndRejectInvalidData() throws Exception {
        // Given
        TemplateEngineRegistry registry = createRegistry();
        SchemaValidator validator = new SchemaValidator();
        GotenbergPdfConverter pdfConverter = createMockPdfConverter();
        DocumentGenerationService service = new DocumentGenerationService(registry, validator, Optional.of(pdfConverter), createMetrics());

        byte[] templateData = createWordTemplate();

        // 提取 Schema
        com.dochub.domain.template.JsonSchemaResult schemaResult =
                registry.getEngine("word").extractSchema(templateData);
        String schemaJson = schemaResult.getSchemaJson();

        // 构造不符合 Schema 的数据：amount 应为 number，传入 string
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("contractNo", "HT-2024-001");
        data.put("partyA", "甲方公司");
        data.put("amount", "不是数字"); // 类型错误

        TemplateDescriptor descriptor = new TemplateDescriptor(
                "tpl-001", "销售合同", "word", "contract",
                schemaJson, LocalDateTime.now(), LocalDateTime.now());

        RenderRequest request = new RenderRequest(descriptor, templateData, data, "docx");

        // When & Then: 应抛出校验异常
        assertThatThrownBy(() -> service.generate(request))
                .isInstanceOf(SchemaValidationException.class);
    }

    @Test
    @DisplayName("渲染 Word 后转换为 PDF（mock GotenbergConverter）")
    void shouldConvertToPdf() throws Exception {
        // Given
        TemplateEngineRegistry registry = createRegistry();
        SchemaValidator validator = new SchemaValidator();
        GotenbergPdfConverter pdfConverter = createMockPdfConverter();
        DocumentGenerationService service = new DocumentGenerationService(registry, validator, Optional.of(pdfConverter), createMetrics());

        byte[] templateData = createWordTemplate();

        // 提取 Schema
        com.dochub.domain.template.JsonSchemaResult schemaResult =
                registry.getEngine("word").extractSchema(templateData);
        String schemaJson = schemaResult.getSchemaJson();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("contractNo", "HT-2024-002");
        data.put("partyA", "乙方公司");
        data.put("amount", 80000);

        TemplateDescriptor descriptor = new TemplateDescriptor(
                "tpl-003", "采购合同", "word", "contract",
                schemaJson, LocalDateTime.now(), LocalDateTime.now());

        // 输出格式为 pdf
        RenderRequest request = new RenderRequest(descriptor, templateData, data, "pdf");

        // When
        RenderResult result = service.generate(request);

        // Then: 验证调用了 PDF 转换
        verify(pdfConverter, times(1)).convertToPdf(any(byte[].class), eq("document.docx"), eq("docx"));

        assertThat(result).isNotNull();
        assertThat(result.getOutputData()).isNotEmpty();
        assertThat(result.getOutputFormat()).isEqualTo("pdf");
        assertThat(result.getFileName()).endsWith(".pdf");
    }
}
