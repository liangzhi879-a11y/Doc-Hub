package com.dochub.infrastructure.engine.excel;

import com.dochub.domain.editor.EditableRegion;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExcelStyleWriter 单元测试。
 * 验证样式回写后占位符语义完整、可正常渲染。
 */
class ExcelStyleWriterTest {

    private final ExcelStyleWriter writer = new ExcelStyleWriter();

    @Test
    @DisplayName("回写字体样式后占位符不被破坏")
    void shouldPreservePlaceholdersAfterFontStyleWrite() throws IOException {
        byte[] templateData = createExcelTemplate("{.name}", "宋体", 12);

        ExcelStructureParser parser = new ExcelStructureParser();
        List<EditableRegion> regions = parser.parse(templateData);

        // 找到字体样式区域
        EditableRegion fontRegion = regions.stream()
                .filter(r -> r.getType() == EditableRegion.RegionType.FONT_STYLE)
                .findFirst()
                .orElse(null);

        if (fontRegion != null) {
            Map<String, Map<String, Object>> edits = new HashMap<>();
            Map<String, Object> fontEdits = new LinkedHashMap<>();
            fontEdits.put("fontFamily", "黑体");
            fontEdits.put("fontSize", 16);
            edits.put(fontRegion.getId(), fontEdits);

            byte[] result = writer.write(templateData, edits);

            // 验证占位符仍存在
            String cellValue = extractCellValue(result);
            assertTrue(cellValue.contains("{.name}"), "占位符 {.name} 应被保留");
        }
    }

    @Test
    @DisplayName("回写表头背景色后占位符不被破坏")
    void shouldPreservePlaceholdersAfterBgColorWrite() throws IOException {
        byte[] templateData = createExcelTemplate("{.title}", "宋体", 12);

        Map<String, Map<String, Object>> edits = new HashMap<>();
        Map<String, Object> tableEdits = new LinkedHashMap<>();
        tableEdits.put("headerBgColor", "#4472C4");
        edits.put("excel-table-Sheet1", tableEdits);

        byte[] result = writer.write(templateData, edits);

        String cellValue = extractCellValue(result);
        assertTrue(cellValue.contains("{.title}"), "占位符 {.title} 应被保留");
    }

    @Test
    @DisplayName("空编辑不改变模板")
    void shouldNotChangeTemplateWithEmptyEdits() throws IOException {
        byte[] templateData = createExcelTemplate("{.name}", "宋体", 12);

        Map<String, Map<String, Object>> edits = new HashMap<>();
        byte[] result = writer.write(templateData, edits);

        String cellValue = extractCellValue(result);
        assertTrue(cellValue.contains("{.name}"), "占位符应被保留");
    }

    // --- 辅助方法 ---

    private byte[] createExcelTemplate(String placeholder, String fontFamily, int fontSize) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            Row row = sheet.createRow(0);
            Cell cell = row.createCell(0);

            CellStyle style = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setFontName(fontFamily);
            font.setFontHeightInPoints((short) fontSize);
            style.setFont(font);
            cell.setCellStyle(style);
            cell.setCellValue(placeholder);

            workbook.write(out);
            return out.toByteArray();
        }
    }

    private String extractCellValue(byte[] excelData) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(excelData))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row row = sheet.getRow(0);
            if (row == null) return "";
            Cell cell = row.getCell(0);
            if (cell == null) return "";
            return cell.getStringCellValue();
        }
    }
}
