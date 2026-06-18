package com.dochub.infrastructure.engine.word;

import com.dochub.domain.editor.EditableRegion;
import com.dochub.domain.editor.EditableRegion.RegionType;
import com.dochub.domain.editor.EditableRegion.StyleOption;
import org.apache.poi.xwpf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.util.*;

/**
 * Word 模板结构解析器。
 * 提取模板中的可编辑区域：页眉、页脚、图片、字体样式、表格样式、页码。
 */
public class WordStructureParser {

    private static final Logger log = LoggerFactory.getLogger(WordStructureParser.class);

    /** 常用字体选项 */
    private static final List<String> FONT_OPTIONS = List.of(
            "宋体", "黑体", "楷体", "仿宋", "微软雅黑", "Arial", "Times New Roman", "Calibri"
    );

    /** 常用字号选项 */
    private static final List<String> SIZE_OPTIONS = List.of(
            "8", "9", "10", "10.5", "11", "12", "14", "16", "18", "22", "24", "26", "28", "36", "48", "72"
    );

    /**
     * 解析 Word 模板，提取可编辑区域。
     */
    public List<EditableRegion> parse(byte[] templateData) {
        List<EditableRegion> regions = new ArrayList<>();

        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(templateData))) {
            // 1. 提取页眉
            extractHeaders(doc, regions);
            // 2. 提取页脚
            extractFooters(doc, regions);
            // 3. 提取图片
            extractImages(doc, regions);
            // 4. 提取字体样式
            extractFontStyles(doc, regions);
            // 5. 提取表格样式
            extractTableStyles(doc, regions);
            // 6. 提取页码设置
            extractPageNumbers(doc, regions);
        } catch (Exception e) {
            throw new com.dochub.domain.exception.RenderException("解析Word模板结构失败", e);
        }

        return regions;
    }

    private void extractHeaders(XWPFDocument doc, List<EditableRegion> regions) {
        List<XWPFHeader> headers = doc.getHeaderList();
        for (int i = 0; i < headers.size(); i++) {
            XWPFHeader header = headers.get(i);
            String text = header.getText();
            if (text != null && !text.isBlank()) {
                Map<String, Object> currentStyle = new LinkedHashMap<>();
                currentStyle.put("text", text.trim());

                Map<String, StyleOption> options = new LinkedHashMap<>();
                options.put("text", new StyleOption("text", "页眉文本", "text", null, text.trim()));

                regions.add(new EditableRegion(
                        "header-" + (i + 1), RegionType.HEADER,
                        "页眉" + (headers.size() > 1 ? (i + 1) : ""),
                        "页眉区域", currentStyle, options
                ));
            }
        }
    }

    private void extractFooters(XWPFDocument doc, List<EditableRegion> regions) {
        List<XWPFFooter> footers = doc.getFooterList();
        for (int i = 0; i < footers.size(); i++) {
            XWPFFooter footer = footers.get(i);
            String text = footer.getText();
            if (text != null && !text.isBlank()) {
                Map<String, Object> currentStyle = new LinkedHashMap<>();
                currentStyle.put("text", text.trim());

                Map<String, StyleOption> options = new LinkedHashMap<>();
                options.put("text", new StyleOption("text", "页脚文本", "text", null, text.trim()));

                regions.add(new EditableRegion(
                        "footer-" + (i + 1), RegionType.FOOTER,
                        "页脚" + (footers.size() > 1 ? (i + 1) : ""),
                        "页脚区域", currentStyle, options
                ));
            }
        }
    }

    private void extractImages(XWPFDocument doc, List<EditableRegion> regions) {
        // 从文档正文段落中提取图片
        int imgIndex = 0;
        for (XWPFParagraph para : doc.getParagraphs()) {
            for (XWPFRun run : para.getRuns()) {
                List<XWPFPicture> pictures = run.getEmbeddedPictures();
                for (XWPFPicture pic : pictures) {
                    imgIndex++;
                    // XWPFPicture 的宽高通过 CTPicture 的 extent2 获取
                    long widthEmu = 0, heightEmu = 0;
                    try {
                        var extent = pic.getCTPicture().getSpPr().getXfrm().getExt();
                        widthEmu = extent.getCx();
                        heightEmu = extent.getCy();
                    } catch (Exception ignored) {}

                    // EMU 转 pt（1 pt = 12700 EMU）
                    double widthPt = widthEmu / 12700.0;
                    double heightPt = heightEmu / 12700.0;

                    Map<String, Object> currentStyle = new LinkedHashMap<>();
                    currentStyle.put("width", widthPt);
                    currentStyle.put("height", heightPt);
                    currentStyle.put("description", pic.getDescription() != null ? pic.getDescription() : "");

                    Map<String, StyleOption> options = new LinkedHashMap<>();
                    options.put("image", new StyleOption("image", "替换图片", "text", null, null));
                    options.put("width", new StyleOption("width", "宽度", "number", null, widthPt));
                    options.put("height", new StyleOption("height", "高度", "number", null, heightPt));

                    String label = "图片" + imgIndex;
                    String desc = pic.getDescription();
                    if (desc != null && !desc.isBlank()) {
                        label = desc;
                    }

                    regions.add(new EditableRegion(
                            "image-" + imgIndex, RegionType.IMAGE, label,
                            "段落图片", currentStyle, options
                    ));
                }
            }
        }

        // 从页眉中提取图片
        for (int h = 0; h < doc.getHeaderList().size(); h++) {
            XWPFHeader header = doc.getHeaderList().get(h);
            for (XWPFParagraph para : header.getParagraphs()) {
                for (XWPFRun run : para.getRuns()) {
                    for (XWPFPicture pic : run.getEmbeddedPictures()) {
                        imgIndex++;
                        long widthEmu = 0, heightEmu = 0;
                        try {
                            var extent = pic.getCTPicture().getSpPr().getXfrm().getExt();
                            widthEmu = extent.getCx();
                            heightEmu = extent.getCy();
                        } catch (Exception ignored) {}

                        double widthPt = widthEmu / 12700.0;
                        double heightPt = heightEmu / 12700.0;

                        Map<String, Object> currentStyle = new LinkedHashMap<>();
                        currentStyle.put("width", widthPt);
                        currentStyle.put("height", heightPt);

                        Map<String, StyleOption> options = new LinkedHashMap<>();
                        options.put("image", new StyleOption("image", "替换图片", "text", null, null));

                        regions.add(new EditableRegion(
                                "image-" + imgIndex, RegionType.IMAGE,
                                "页眉图片" + (doc.getHeaderList().size() > 1 ? (h + 1) : ""),
                                "页眉图片", currentStyle, options
                        ));
                    }
                }
            }
        }
    }

    private void extractFontStyles(XWPFDocument doc, List<EditableRegion> regions) {
        // 收集文档中使用的字体样式
        Map<String, Map<String, Object>> seenFonts = new LinkedHashMap<>();

        for (XWPFParagraph para : doc.getParagraphs()) {
            for (XWPFRun run : para.getRuns()) {
                String fontFamily = run.getFontFamily();
                int fontSize = run.getFontSize();

                // 跳过占位符所在的 run
                String text = run.getText(0);
                if (text != null && text.contains("{{")) continue;

                if (fontFamily != null || fontSize > 0) {
                    String key = (fontFamily != null ? fontFamily : "default") + "-" + fontSize;
                    if (!seenFonts.containsKey(key)) {
                        Map<String, Object> style = new LinkedHashMap<>();
                        style.put("fontFamily", fontFamily != null ? fontFamily : "宋体");
                        style.put("fontSize", fontSize > 0 ? fontSize : 12);
                        style.put("bold", run.isBold());
                        style.put("italic", run.isItalic());
                        seenFonts.put(key, style);
                    }
                }
            }
        }

        int fontIndex = 0;
        for (Map.Entry<String, Map<String, Object>> entry : seenFonts.entrySet()) {
            fontIndex++;
            Map<String, Object> currentStyle = entry.getValue();

            Map<String, StyleOption> options = new LinkedHashMap<>();
            options.put("fontFamily", new StyleOption("fontFamily", "字体", "select", FONT_OPTIONS, currentStyle.get("fontFamily")));
            options.put("fontSize", new StyleOption("fontSize", "字号", "select", SIZE_OPTIONS, currentStyle.get("fontSize")));
            options.put("bold", new StyleOption("bold", "加粗", "select", List.of("true", "false"), currentStyle.get("bold")));
            options.put("italic", new StyleOption("italic", "斜体", "select", List.of("true", "false"), currentStyle.get("italic")));

            regions.add(new EditableRegion(
                    "font-" + fontIndex, RegionType.FONT_STYLE,
                    "字体样式" + fontIndex,
                    "段落文本", currentStyle, options
            ));
        }
    }

    private void extractTableStyles(XWPFDocument doc, List<EditableRegion> regions) {
        List<XWPFTable> tables = doc.getTables();
        for (int i = 0; i < tables.size(); i++) {
            XWPFTable table = tables.get(i);
            Map<String, Object> currentStyle = new LinkedHashMap<>();

            // 表格宽度
            currentStyle.put("width", table.getWidth());

            // 第一行样式作为参考
            if (table.getNumberOfRows() > 0) {
                XWPFTableRow firstRow = table.getRow(0);
                if (!firstRow.getTableCells().isEmpty()) {
                    XWPFTableCell cell = firstRow.getTableCells().get(0);
                    XWPFParagraph para = cell.getParagraphs().isEmpty() ? null : cell.getParagraphs().get(0);
                    if (para != null && !para.getRuns().isEmpty()) {
                        XWPFRun run = para.getRuns().get(0);
                        currentStyle.put("headerFontFamily", run.getFontFamily() != null ? run.getFontFamily() : "宋体");
                        currentStyle.put("headerFontSize", run.getFontSize() > 0 ? run.getFontSize() : 12);
                        currentStyle.put("headerBold", run.isBold());
                    }
                    // 背景色
                    String bgColor = cell.getColor();
                    currentStyle.put("headerBgColor", bgColor != null ? bgColor : "#FFFFFF");
                }
            }

            Map<String, StyleOption> options = new LinkedHashMap<>();
            options.put("headerFontFamily", new StyleOption("headerFontFamily", "表头字体", "select", FONT_OPTIONS, currentStyle.get("headerFontFamily")));
            options.put("headerFontSize", new StyleOption("headerFontSize", "表头字号", "select", SIZE_OPTIONS, currentStyle.get("headerFontSize")));
            options.put("headerBold", new StyleOption("headerBold", "表头加粗", "select", List.of("true", "false"), currentStyle.get("headerBold")));
            options.put("headerBgColor", new StyleOption("headerBgColor", "表头背景色", "color", null, currentStyle.get("headerBgColor")));

            regions.add(new EditableRegion(
                    "table-" + (i + 1), RegionType.TABLE_STYLE,
                    "表格" + (i + 1) + "样式",
                    "表格" + (i + 1), currentStyle, options
            ));
        }
    }

    private void extractPageNumbers(XWPFDocument doc, List<EditableRegion> regions) {
        for (XWPFFooter footer : doc.getFooterList()) {
            for (XWPFParagraph para : footer.getParagraphs()) {
                String text = para.getText();
                // 检查页脚是否包含页码字段或数字
                if (text != null && !text.isBlank()) {
                    // 检查 CTR 中是否包含 fldChar（域字符）
                    boolean hasFieldChar = false;
                    for (XWPFRun run : para.getRuns()) {
                        if (!run.getCTR().getFldCharList().isEmpty()) {
                            hasFieldChar = true;
                            break;
                        }
                    }
                    if (hasFieldChar) {
                        Map<String, Object> currentStyle = new LinkedHashMap<>();
                        currentStyle.put("enabled", true);
                        Map<String, StyleOption> options = new LinkedHashMap<>();
                        options.put("enabled", new StyleOption("enabled", "显示页码", "select", List.of("true", "false"), true));
                        regions.add(new EditableRegion("page-number", RegionType.PAGE_NUMBER, "页码", "页脚", currentStyle, options));
                        return;
                    }
                }
            }
        }
    }
}
