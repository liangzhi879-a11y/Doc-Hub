package com.dochub.infrastructure.engine.excel;

import com.dochub.domain.editor.EditableRegion;
import com.dochub.domain.exception.RenderException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

/**
 * Excel 模板样式回写器。
 * 基于 EditableRegion 的修改值回写模板样式，保留占位符语义不变。
 */
public class ExcelStyleWriter {

    private static final Logger log = LoggerFactory.getLogger(ExcelStyleWriter.class);

    /**
     * 将编辑结果回写到 Excel 模板。
     *
     * @param templateData 原始模板字节数据
     * @param edits        编辑结果（key=regionId, value=修改后的样式属性）
     * @return 回写后的模板字节数据
     */
    public byte[] write(byte[] templateData, Map<String, Map<String, Object>> edits) {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(templateData));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            ExcelStructureParser parser = new ExcelStructureParser();
            List<EditableRegion> regions = parser.parse(templateData);

            for (EditableRegion region : regions) {
                Map<String, Object> editValues = edits.get(region.getId());
                if (editValues == null || editValues.isEmpty()) continue;

                switch (region.getType()) {
                    case FONT_STYLE -> applyFontStyleEdit(workbook, region, editValues);
                    case TABLE_STYLE -> applyTableStyleEdit(workbook, region, editValues);
                    case HEADER -> applyHeaderEdit(workbook, region, editValues);
                    case FOOTER -> applyFooterEdit(workbook, region, editValues);
                    default -> log.warn("不支持的区域类型: {}", region.getType());
                }
            }

            workbook.write(out);
            return out.toByteArray();

        } catch (Exception e) {
            throw new RenderException("Excel 样式回写失败", e);
        }
    }

    private void applyFontStyleEdit(Workbook workbook, EditableRegion region, Map<String, Object> edits) {
        // 从 region id 提取 sheet 名称
        String sheetName = extractSheetName(region.getId(), "excel-font-");
        Sheet sheet = workbook.getSheet(sheetName);
        if (sheet == null) return;

        // 获取原始样式 key
        Map<String, Object> currentStyle = region.getCurrentStyle();
        String origFontFamily = currentStyle.get("fontFamily") != null ? currentStyle.get("fontFamily").toString() : null;
        int origFontSize = currentStyle.get("fontSize") != null ? ((Number) currentStyle.get("fontSize")).intValue() : 12;
        boolean origBold = Boolean.TRUE.equals(currentStyle.get("bold"));

        // 遍历单元格，匹配相同样式的进行修改
        for (Row row : sheet) {
            if (row == null) continue;
            for (Cell cell : row) {
                if (cell == null) continue;
                CellStyle cellStyle = cell.getCellStyle();
                if (cellStyle == null) continue;

                Font font = workbook.getFontAt(cellStyle.getFontIndex());
                boolean matches = (font.getFontName().equals(origFontFamily) || origFontFamily == null)
                        && font.getFontHeightInPoints() == origFontSize
                        && font.getBold() == origBold;

                if (matches) {
                    // 创建新字体（避免修改共享字体影响其他单元格）
                    Font newFont = workbook.createFont();
                    newFont.setFontName(edits.containsKey("fontFamily")
                            ? edits.get("fontFamily").toString() : font.getFontName());
                    newFont.setFontHeightInPoints(edits.containsKey("fontSize")
                            ? (short) Integer.parseInt(edits.get("fontSize").toString()) : font.getFontHeightInPoints());
                    newFont.setBold(edits.containsKey("bold")
                            ? Boolean.parseBoolean(edits.get("bold").toString()) : font.getBold());

                    // 创建新样式
                    CellStyle newStyle = workbook.createCellStyle();
                    newStyle.cloneStyleFrom(cellStyle);
                    newStyle.setFont(newFont);
                    cell.setCellStyle(newStyle);
                }
            }
        }
    }

    private void applyTableStyleEdit(Workbook workbook, EditableRegion region, Map<String, Object> edits) {
        String sheetName = extractSheetName(region.getId(), "excel-table-");
        Sheet sheet = workbook.getSheet(sheetName);
        if (sheet == null) return;

        // 表头背景色
        Object bgColor = edits.get("headerBgColor");
        if (bgColor != null && sheet.getPhysicalNumberOfRows() > 0) {
            Row firstRow = sheet.getRow(0);
            if (firstRow != null) {
                for (Cell cell : firstRow) {
                    if (cell == null) continue;
                    CellStyle style = cell.getCellStyle();
                    if (style == null) continue;

                    CellStyle newStyle = workbook.createCellStyle();
                    newStyle.cloneStyleFrom(style);

                    // 设置背景色
                    byte[] rgb = hexToRgb(bgColor.toString());
                    if (rgb != null) {
                        XSSFColor color = new XSSFColor(rgb, null);
                        newStyle.setFillForegroundColor(color);
                        newStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                    }

                    cell.setCellStyle(newStyle);
                }
            }
        }

        // 边框样式
        Object borderStyle = edits.get("borderStyle");
        if (borderStyle != null) {
            BorderStyle bs = BorderStyle.valueOf(borderStyle.toString());
            for (Row row : sheet) {
                if (row == null) continue;
                for (Cell cell : row) {
                    if (cell == null) continue;
                    CellStyle style = cell.getCellStyle();
                    if (style == null) continue;

                    CellStyle newStyle = workbook.createCellStyle();
                    newStyle.cloneStyleFrom(style);
                    newStyle.setBorderTop(bs);
                    newStyle.setBorderBottom(bs);
                    newStyle.setBorderLeft(bs);
                    newStyle.setBorderRight(bs);
                    cell.setCellStyle(newStyle);
                }
            }
        }
    }

    private void applyHeaderEdit(Workbook workbook, EditableRegion region, Map<String, Object> edits) {
        String sheetName = extractSheetName(region.getId(), "excel-header-");
        Sheet sheet = workbook.getSheet(sheetName);
        if (sheet == null) return;

        Object textValue = edits.get("text");
        if (textValue != null) {
            Header header = sheet.getHeader();
            header.setCenter(textValue.toString());
        }
    }

    private void applyFooterEdit(Workbook workbook, EditableRegion region, Map<String, Object> edits) {
        String sheetName = extractSheetName(region.getId(), "excel-footer-");
        Sheet sheet = workbook.getSheet(sheetName);
        if (sheet == null) return;

        Object textValue = edits.get("text");
        if (textValue != null) {
            Footer footer = sheet.getFooter();
            footer.setCenter(textValue.toString());
        }
    }

    /**
     * 从 region id 提取 Sheet 名称。
     * 格式：excel-font-SheetName-N 或 excel-table-SheetName
     */
    private String extractSheetName(String id, String prefix) {
        String suffix = id.substring(prefix.length());
        // 去掉末尾的序号（如 "-1"）
        int lastDash = suffix.lastIndexOf('-');
        if (lastDash > 0) {
            return suffix.substring(0, lastDash);
        }
        return suffix;
    }

    /**
     * 十六进制颜色转 RGB 字节数组。
     */
    private byte[] hexToRgb(String hex) {
        try {
            hex = hex.replace("#", "");
            if (hex.length() != 6) return null;
            return new byte[]{
                    (byte) Integer.parseInt(hex.substring(0, 2), 16),
                    (byte) Integer.parseInt(hex.substring(2, 4), 16),
                    (byte) Integer.parseInt(hex.substring(4, 6), 16)
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
