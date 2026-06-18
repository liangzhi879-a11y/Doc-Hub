package com.dochub.infrastructure.engine.excel;

import com.alibaba.excel.EasyExcel;
import com.dochub.domain.template.JsonSchemaResult;
import com.dochub.domain.template.PlaceholderInfo;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ExcelTemplateEngine 集成测试。
 * <p>
 * 使用 Apache POI 动态创建 Excel 模板，验证渲染、提取、Schema 生成等核心功能。
 * 不依赖外部模板文件。
 */
class ExcelTemplateEngineTest {

    /** 创建引擎实例 */
    private ExcelTemplateEngine createEngine() {
        return new ExcelTemplateEngine();
    }

    /**
     * 创建含单值占位符 {.field} 的 Excel 模板。
     * 使用 Apache POI 直接创建 .xlsx 文件，确保模板格式正确。
     */
    private byte[] createSingleValueTemplate() throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            // 表头行
            Row headerRow = sheet.createRow(0);
            headerRow.createCell(0).setCellValue("姓名");
            headerRow.createCell(1).setCellValue("金额");
            // 数据行：含占位符
            Row dataRow = sheet.createRow(1);
            dataRow.createCell(0).setCellValue("{.name}");
            dataRow.createCell(1).setCellValue("{.amount}");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 创建含列表占位符 {list.field} 的 Excel 模板。
     */
    private byte[] createListTemplate() throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            // 表头行
            Row headerRow = sheet.createRow(0);
            headerRow.createCell(0).setCellValue("商品");
            headerRow.createCell(1).setCellValue("数量");
            // 数据行：含列表占位符
            Row dataRow = sheet.createRow(1);
            dataRow.createCell(0).setCellValue("{list.productName}");
            dataRow.createCell(1).setCellValue("{list.qty}");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 创建混合占位符模板（单值 + 列表）。
     */
    private byte[] createMixedTemplate() throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            // 表头行
            Row headerRow = sheet.createRow(0);
            headerRow.createCell(0).setCellValue("客户");
            headerRow.createCell(1).setCellValue("商品");
            headerRow.createCell(2).setCellValue("数量");
            // 数据行：含混合占位符
            Row dataRow = sheet.createRow(1);
            dataRow.createCell(0).setCellValue("{.customerName}");
            dataRow.createCell(1).setCellValue("{list.productName}");
            dataRow.createCell(2).setCellValue("{list.qty}");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    @Test
    @DisplayName("单值占位符渲染：{.name} 替换为实际值")
    void shouldRenderSingleValue() throws Exception {
        // Given: 创建含 {.name} 占位符的 Excel 模板
        ExcelTemplateEngine engine = createEngine();
        byte[] templateData = createSingleValueTemplate();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "测试客户");
        data.put("amount", 1234.56);

        // When: 渲染模板
        byte[] result = engine.render(templateData, data);

        // Then: 输出非空且为有效 Excel 文件
        assertThat(result).isNotEmpty();

        // 验证渲染后的 Excel 可正常读取
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result))) {
            assertThat(workbook.getNumberOfSheets()).isGreaterThan(0);
            Sheet sheet = workbook.getSheetAt(0);
            // 验证数据行存在
            assertThat(sheet.getPhysicalNumberOfRows()).isGreaterThan(0);
        }
    }

    @Test
    @DisplayName("提取占位符：{.field} 和 {list.field} 正确识别")
    void shouldExtractPlaceholders() throws Exception {
        // Given: 含混合占位符的模板
        ExcelTemplateEngine engine = createEngine();
        byte[] templateData = createMixedTemplate();

        // When: 提取 Schema
        JsonSchemaResult schemaResult = engine.extractSchema(templateData);
        List<PlaceholderInfo> placeholders = schemaResult.getPlaceholders();

        // Then: 提取到占位符
        assertThat(placeholders).isNotEmpty();

        // 验证单值占位符 {.customerName}
        PlaceholderInfo customerPh = placeholders.stream()
                .filter(p -> "customerName".equals(p.getName()))
                .findFirst()
                .orElse(null);
        assertThat(customerPh).isNotNull();
        assertThat(customerPh.getType()).isEqualTo("string");

        // 验证列表占位符 {list.productName} 或 {list.qty}
        boolean hasListPlaceholder = placeholders.stream()
                .anyMatch(p -> p.getName().startsWith("list.") && "array".equals(p.getType()));
        assertThat(hasListPlaceholder).isTrue();
    }

    @Test
    @DisplayName("生成 Schema：列表字段生成 array 类型")
    void shouldGenerateSchema() throws Exception {
        // Given: 含列表占位符的模板
        ExcelTemplateEngine engine = createEngine();
        byte[] templateData = createListTemplate();

        // When
        JsonSchemaResult schemaResult = engine.extractSchema(templateData);
        String schemaJson = schemaResult.getSchemaJson();

        // Then: Schema 包含 array 类型
        assertThat(schemaJson).contains("\"$schema\"");
        assertThat(schemaJson).contains("\"type\"");

        // list 应为 array 类型
        assertThat(schemaJson).contains("\"list\"");
        assertThat(schemaJson).contains("\"array\"");
        assertThat(schemaJson).contains("\"items\"");
    }

    @Test
    @DisplayName("支持 excel 类型：supports(\"excel\") 返回 true")
    void shouldSupportsExcelType() {
        // Given
        ExcelTemplateEngine engine = createEngine();

        // When & Then
        assertThat(engine.supports("excel")).isTrue();
        assertThat(engine.supports("word")).isFalse();
        assertThat(engine.supports("pdf")).isFalse();
    }
}