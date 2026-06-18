package com.dochub.infrastructure.engine.excel;

import com.dochub.domain.editor.EditableRegion;
import com.dochub.domain.editor.EditableRegion.RegionType;
import com.dochub.domain.editor.EditableRegion.StyleOption;
import org.apache.poi.ss.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.util.*;

/**
 * Excel 模板结构解析器。
 * 提取模板中的可编辑区域：字体样式、表格样式、行高、列宽等。
 */
public class ExcelStructureParser {

    private static final Logger log = LoggerFactory.getLogger(ExcelStructureParser.class);

    private static final List<String> FONT_OPTIONS = List.of(
            "宋体", "黑体", "楷体", "仿宋", "微软雅黑", "Arial", "Times New Roman", "Calibri"
    );

    private static final List<String> SIZE_OPTIONS = List.of(
            "8", "9", "10", "10.5", "11", "12", "14", "16", "18", "22", "24", "26", "28", "36", "48", "72"
    );

    /**
     * 解析 Excel 模板，提取可编辑区域。
     */
    public List<EditableRegion> parse(byte[] templateData) {
        List<EditableRegion> regions = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(templateData))) {
            for (int s = 0; s < workbook.getNumberOfSheets(); s++) {
                Sheet sheet = workbook.getSheetAt(s);
                String sheetName = sheet.getSheetName();

                // 1. 提取字体样式
                extractFontStyles(sheet, sheetName, regions);
                // 2. 提取表格样式
                extractTableStyles(sheet, sheetName, regions);
                // 3. 提取页眉页脚
                extractHeaderFooter(sheet, sheetName, regions);
            }
        } catch (Exception e) {
            throw new com.dochub.domain.exception.RenderException("解析Excel模板结构失败", e);
        }

        return regions;
    }

    private void extractFontStyles(Sheet sheet, String sheetName, List<EditableRegion> regions) {
        Map<String, Map<String, Object>> seenStyles = new LinkedHashMap<>();

        for (Row row : sheet) {
            if (row == null) continue;
            for (Cell cell : row) {
                if (cell == null) continue;
                CellStyle cellStyle = cell.getCellStyle();
                if (cellStyle == null) continue;

                Font font = sheet.getWorkbook().getFontAt(cellStyle.getFontIndex());
                String fontKey = font.getFontName() + "-" + font.getFontHeightInPoints()
                        + "-" + font.getBold() + "-" + cellStyle.getAlignment().name();

                if (!seenStyles.containsKey(fontKey)) {
                    Map<String, Object> style = new LinkedHashMap<>();
                    style.put("fontFamily", font.getFontName());
                    style.put("fontSize", font.getFontHeightInPoints());
                    style.put("bold", font.getBold());
                    style.put("alignment", cellStyle.getAlignment().name());
                    seenStyles.put(fontKey, style);
                }
            }
        }

        int idx = 0;
        for (Map.Entry<String, Map<String, Object>> entry : seenStyles.entrySet()) {
            idx++;
            Map<String, Object> currentStyle = entry.getValue();

            Map<String, StyleOption> options = new LinkedHashMap<>();
            options.put("fontFamily", new StyleOption("fontFamily", "字体", "select", FONT_OPTIONS, currentStyle.get("fontFamily")));
            options.put("fontSize", new StyleOption("fontSize", "字号", "select", SIZE_OPTIONS, currentStyle.get("fontSize")));
            options.put("bold", new StyleOption("bold", "加粗", "select", List.of("true", "false"), currentStyle.get("bold")));
            options.put("alignment", new StyleOption("alignment", "对齐", "select",
                    List.of("LEFT", "CENTER", "RIGHT"), currentStyle.get("alignment")));

            regions.add(new EditableRegion(
                    "excel-font-" + sheetName + "-" + idx, RegionType.FONT_STYLE,
                    sheetName + " 字体样式" + idx,
                    "Sheet: " + sheetName, currentStyle, options
            ));
        }
    }

    private void extractTableStyles(Sheet sheet, String sheetName, List<EditableRegion> regions) {
        // 检查第一行是否有背景色（表头行）
        Row firstRow = sheet.getRow(0);
        if (firstRow != null) {
            Cell firstCell = firstRow.getCell(0);
            if (firstCell != null) {
                CellStyle style = firstCell.getCellStyle();
                Map<String, Object> currentStyle = new LinkedHashMap<>();

                // 背景色
                if (style.getFillForegroundColorColor() instanceof org.apache.poi.xssf.usermodel.XSSFColor xssfColor) {
                    byte[] rgb = xssfColor.getRGB();
                    if (rgb != null && rgb.length >= 3) {
                        String hexColor = String.format("#%02X%02X%02X",
                                rgb[0] & 0xFF, rgb[1] & 0xFF, rgb[2] & 0xFF);
                        currentStyle.put("headerBgColor", hexColor);
                    }
                }
                if (!currentStyle.containsKey("headerBgColor")) {
                    currentStyle.put("headerBgColor", "#FFFFFF");
                }

                // 边框
                currentStyle.put("borderStyle", style.getBorderTop().name());

                Map<String, StyleOption> options = new LinkedHashMap<>();
                options.put("headerBgColor", new StyleOption("headerBgColor", "表头背景色", "color", null, currentStyle.get("headerBgColor")));
                options.put("borderStyle", new StyleOption("borderStyle", "边框样式", "select",
                        List.of("NONE", "THIN", "MEDIUM", "THICK"), currentStyle.get("borderStyle")));

                regions.add(new EditableRegion(
                        "excel-table-" + sheetName, RegionType.TABLE_STYLE,
                        sheetName + " 表格样式",
                        "Sheet: " + sheetName, currentStyle, options
                ));
            }
        }
    }

    private void extractHeaderFooter(Sheet sheet, String sheetName, List<EditableRegion> regions) {
        org.apache.poi.ss.usermodel.Header header = sheet.getHeader();
        if (header != null) {
            String headerText = header.getLeft() + header.getCenter() + header.getRight();
            if (!headerText.isBlank()) {
                Map<String, Object> currentStyle = new LinkedHashMap<>();
                currentStyle.put("text", headerText.trim());
                Map<String, StyleOption> options = new LinkedHashMap<>();
                options.put("text", new StyleOption("text", "页眉文本", "text", null, headerText.trim()));
                regions.add(new EditableRegion(
                        "excel-header-" + sheetName, RegionType.HEADER,
                        sheetName + " 页眉", "Sheet: " + sheetName, currentStyle, options
                ));
            }
        }

        org.apache.poi.ss.usermodel.Footer footer = sheet.getFooter();
        if (footer != null) {
            String footerText = footer.getLeft() + footer.getCenter() + footer.getRight();
            if (!footerText.isBlank()) {
                Map<String, Object> currentStyle = new LinkedHashMap<>();
                currentStyle.put("text", footerText.trim());
                Map<String, StyleOption> options = new LinkedHashMap<>();
                options.put("text", new StyleOption("text", "页脚文本", "text", null, footerText.trim()));
                regions.add(new EditableRegion(
                        "excel-footer-" + sheetName, RegionType.FOOTER,
                        sheetName + " 页脚", "Sheet: " + sheetName, currentStyle, options
                ));
            }
        }
    }
}
