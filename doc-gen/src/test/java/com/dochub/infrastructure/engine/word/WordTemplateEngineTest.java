package com.dochub.infrastructure.engine.word;

import com.dochub.domain.template.JsonSchemaResult;
import com.dochub.domain.template.PlaceholderInfo;
import com.deepoove.poi.data.Tables;
import com.deepoove.poi.data.Rows;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * WordTemplateEngine 集成测试。
 * <p>
 * 使用 Apache POI 动态创建 Word 模板，验证渲染、提取、Schema 生成等核心功能。
 * 不依赖外部模板文件。
 */
class WordTemplateEngineTest {

    /** 创建引擎实例（使用空函数提供者，不注册任何管道函数） */
    private WordTemplateEngine createEngine() {
        var functionProvider = new org.springframework.beans.factory.ObjectProvider<com.dochub.domain.template.RenderFunction>() {
            @Override
            public com.dochub.domain.template.RenderFunction getObject() { return null; }
            @Override
            public com.dochub.domain.template.RenderFunction getObject(Object... args) { return null; }
            @Override
            public com.dochub.domain.template.RenderFunction getIfAvailable() { return null; }
            @Override
            public com.dochub.domain.template.RenderFunction getIfUnique() { return null; }
            @Override
            public Iterator<com.dochub.domain.template.RenderFunction> iterator() {
                return Collections.<com.dochub.domain.template.RenderFunction>emptyList().iterator();
            }
            @Override
            public Stream<com.dochub.domain.template.RenderFunction> orderedStream() {
                return Stream.empty();
            }
        };
        // 使用 mock 的 RenderFunctionResolver（实际不会调用到）
        com.dochub.infrastructure.engine.function.RenderFunctionResolver resolver = mock(
                com.dochub.infrastructure.engine.function.RenderFunctionResolver.class);
        return new WordTemplateEngine(functionProvider, resolver);
    }

    /**
     * 创建包含简单文本占位符的 Word 文档字节数组。
     */
    private byte[] createSimpleWordTemplate(String... texts) throws Exception {
        try (XWPFDocument doc = new XWPFDocument()) {
            for (String text : texts) {
                XWPFParagraph para = doc.createParagraph();
                XWPFRun run = para.createRun();
                run.setText(text);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 创建含表格的 Word 文档（用于动态表格测试）。
     * 使用 poi-tl 的 {{#table}} 表格标签，传入 TableRenderData 对象。
     */
    private byte[] createTableWordTemplate() throws Exception {
        try (XWPFDocument doc = new XWPFDocument()) {
            // 标题段落
            XWPFParagraph titlePara = doc.createParagraph();
            titlePara.createRun().setText("订单明细");

            // 创建表格占位符：{{#table}} 标签用于插入整个表格
            XWPFParagraph tablePara = doc.createParagraph();
            tablePara.createRun().setText("{{#table}}");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 从 XWPFDocument 中提取所有文本（段落 + 表格）。
     */
    private String extractAllText(XWPFDocument doc) {
        StringBuilder sb = new StringBuilder();
        for (XWPFParagraph para : doc.getParagraphs()) {
            sb.append(para.getText());
        }
        for (XWPFTable table : doc.getTables()) {
            for (int r = 0; r < table.getNumberOfRows(); r++) {
                for (var cell : table.getRow(r).getTableCells()) {
                    for (XWPFParagraph para : cell.getParagraphs()) {
                        sb.append(para.getText());
                    }
                }
            }
        }
        return sb.toString();
    }

    @Test
    @DisplayName("文本占位符渲染：{{name}} 替换为实际值")
    void shouldRenderTextPlaceholder() throws Exception {
        // Given: 创建含 {{name}} 占位符的 Word 模板
        WordTemplateEngine engine = createEngine();
        byte[] templateData = createSimpleWordTemplate("你好，{{name}}！");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "张三");

        // When: 渲染模板
        byte[] result = engine.render(templateData, data);

        // Then: 输出非空且包含替换后的文本
        assertThat(result).isNotEmpty();
        // 验证渲染后的文档可以正常解析
        try (XWPFDocument renderedDoc = new XWPFDocument(new java.io.ByteArrayInputStream(result))) {
            String fullText = extractAllText(renderedDoc);
            assertThat(fullText).contains("张三");
            assertThat(fullText).doesNotContain("{{name}}");
        }
    }

    @Test
    @DisplayName("提取多个占位符并推测类型")
    void shouldExtractPlaceholders() throws Exception {
        // Given: 含多个占位符的模板
        WordTemplateEngine engine = createEngine();
        byte[] templateData = createSimpleWordTemplate(
                "姓名：{{name}}",
                "金额：{{amount}}",
                "明细：{{items}}"
        );

        // When: 提取 Schema（内部调用 PlaceholderExtractor）
        JsonSchemaResult schemaResult = engine.extractSchema(templateData);
        List<PlaceholderInfo> placeholders = schemaResult.getPlaceholders();

        // Then: 提取到 3 个占位符
        assertThat(placeholders).hasSize(3);

        // 验证 name → string 类型
        PlaceholderInfo namePh = placeholders.stream()
                .filter(p -> "name".equals(p.getName())).findFirst().orElseThrow();
        assertThat(namePh.getType()).isEqualTo("string");

        // 验证 amount → number 类型（命名约定推测）
        PlaceholderInfo amountPh = placeholders.stream()
                .filter(p -> "amount".equals(p.getName())).findFirst().orElseThrow();
        assertThat(amountPh.getType()).isEqualTo("number");

        // 验证 items → array 类型（命名约定推测）
        PlaceholderInfo itemsPh = placeholders.stream()
                .filter(p -> "items".equals(p.getName())).findFirst().orElseThrow();
        assertThat(itemsPh.getType()).isEqualTo("array");
    }

    @Test
    @DisplayName("生成 JSON Schema：amount→number、items→array")
    void shouldGenerateSchema() throws Exception {
        // Given
        WordTemplateEngine engine = createEngine();
        byte[] templateData = createSimpleWordTemplate(
                "客户：{{name}}",
                "金额：{{amount}}",
                "列表：{{items}}"
        );

        // When
        JsonSchemaResult schemaResult = engine.extractSchema(templateData);
        String schemaJson = schemaResult.getSchemaJson();

        // Then: Schema 包含正确的类型定义
        assertThat(schemaJson).contains("\"$schema\"");
        assertThat(schemaJson).contains("\"type\"");

        // amount 应为 number
        assertThat(schemaJson).contains("\"amount\"");
        assertThat(schemaJson).contains("\"number\"");

        // items 应为 array
        assertThat(schemaJson).contains("\"items\"");
        assertThat(schemaJson).contains("\"array\"");

        // name 应为 string
        assertThat(schemaJson).contains("\"name\"");
        assertThat(schemaJson).contains("\"string\"");
    }

    @Test
    @DisplayName("动态表格渲染：{{#table}} 传入 TableRenderData 渲染表格")
    void shouldRenderDynamicTable() throws Exception {
        // Given: 含 {{#table}} 占位符的 Word 模板
        WordTemplateEngine engine = createEngine();
        byte[] templateData = createTableWordTemplate();

        // 使用 poi-tl 的 Tables API 构造表格数据
        var tableData = Tables.of(
                Rows.of("商品名称", "数量").center().create(),
                Rows.of("笔记本", "10").create(),
                Rows.of("钢笔", "20").create(),
                Rows.of("橡皮", "30").create()
        ).create();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("table", tableData);

        // When: 渲染模板
        byte[] result = engine.render(templateData, data);

        // Then: 渲染成功，输出非空
        assertThat(result).isNotEmpty();

        // 验证渲染后的文档可正常解析
        try (XWPFDocument renderedDoc = new XWPFDocument(new java.io.ByteArrayInputStream(result))) {
            // 表格应存在
            assertThat(renderedDoc.getTables()).isNotEmpty();

            // 收集所有文本验证数据替换
            String text = extractAllText(renderedDoc);
            // 验证模板占位符已被替换
            assertThat(text).doesNotContain("{{#table}}");
            // 验证数据已填充
            assertThat(text).contains("笔记本");
            assertThat(text).contains("钢笔");
            assertThat(text).contains("橡皮");
        }
    }

    @Test
    @DisplayName("支持 word 类型：supports(\"word\") 返回 true")
    void shouldSupportsWordType() {
        // Given
        WordTemplateEngine engine = createEngine();

        // When & Then
        assertThat(engine.supports("word")).isTrue();
        assertThat(engine.supports("excel")).isFalse();
        assertThat(engine.supports("pdf")).isFalse();
    }
}
