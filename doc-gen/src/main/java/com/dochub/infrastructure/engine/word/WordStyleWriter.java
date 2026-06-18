package com.dochub.infrastructure.engine.word;

import com.dochub.domain.editor.EditableRegion;
import com.dochub.domain.exception.RenderException;
import org.apache.poi.xwpf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Word 模板样式回写器。
 * 基于 EditableRegion 的修改值回写模板样式，保留占位符语义不变。
 */
public class WordStyleWriter {

    private static final Logger log = LoggerFactory.getLogger(WordStyleWriter.class);

    /**
     * 将编辑结果回写到 Word 模板。
     *
     * @param templateData 原始模板字节数据
     * @param edits        编辑结果（key=regionId, value=修改后的样式属性）
     * @return 回写后的模板字节数据
     */
    public byte[] write(byte[] templateData, Map<String, Map<String, Object>> edits) {
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(templateData));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            // 先解析当前可编辑区域，获取位置信息
            WordStructureParser parser = new WordStructureParser();
            List<EditableRegion> regions = parser.parse(templateData);

            for (EditableRegion region : regions) {
                Map<String, Object> editValues = edits.get(region.getId());
                if (editValues == null || editValues.isEmpty()) {
                    continue;
                }

                switch (region.getType()) {
                    case HEADER -> applyHeaderEdit(doc, region, editValues);
                    case FOOTER -> applyFooterEdit(doc, region, editValues);
                    case IMAGE -> applyImageEdit(doc, region, editValues);
                    case FONT_STYLE -> applyFontStyleEdit(doc, region, editValues);
                    case TABLE_STYLE -> applyTableStyleEdit(doc, region, editValues);
                    case PAGE_NUMBER -> applyPageNumberEdit(doc, region, editValues);
                    default -> log.warn("不支持的区域类型: {}", region.getType());
                }
            }

            doc.write(out);
            return out.toByteArray();

        } catch (IOException e) {
            throw new RenderException("Word 样式回写失败", e);
        }
    }

    private void applyHeaderEdit(XWPFDocument doc, EditableRegion region, Map<String, Object> edits) {
        // 从 region id 提取索引
        int index = extractIndex(region.getId(), "header-");
        List<XWPFHeader> headers = doc.getHeaderList();
        if (index < 1 || index > headers.size()) return;

        XWPFHeader header = headers.get(index - 1);
        Object textValue = edits.get("text");
        if (textValue != null) {
            String newText = textValue.toString();
            // 清除现有段落文本，保留占位符
            for (XWPFParagraph para : header.getParagraphs()) {
                clearNonPlaceholderRuns(para);
                if (!para.getRuns().isEmpty() || !newText.isEmpty()) {
                    // 如果段落有占位符 run，在占位符前/后插入文本
                    para.createRun().setText(newText, 0);
                }
            }
        }
    }

    private void applyFooterEdit(XWPFDocument doc, EditableRegion region, Map<String, Object> edits) {
        int index = extractIndex(region.getId(), "footer-");
        List<XWPFFooter> footers = doc.getFooterList();
        if (index < 1 || index > footers.size()) return;

        XWPFFooter footer = footers.get(index - 1);
        Object textValue = edits.get("text");
        if (textValue != null) {
            String newText = textValue.toString();
            for (XWPFParagraph para : footer.getParagraphs()) {
                clearNonPlaceholderRuns(para);
                para.createRun().setText(newText, 0);
            }
        }
    }

    private void applyImageEdit(XWPFDocument doc, EditableRegion region, Map<String, Object> edits) {
        // 图片替换：如果提供了 base64 图片数据，替换对应位置的图片
        Object imageData = edits.get("image");
        if (imageData instanceof String base64Str) {
            // 图片替换需要通过 XWPFRun 的 picture 引用来操作
            // 当前版本记录日志，完整实现需要更复杂的 POI 操作
            log.info("图片替换请求: regionId={}, 图片数据长度={}", region.getId(), base64Str.length());
        }

        // 调整图片尺寸
        Object widthObj = edits.get("width");
        Object heightObj = edits.get("height");
        if (widthObj != null || heightObj != null) {
            log.info("图片尺寸调整: regionId={}, width={}, height={}", region.getId(), widthObj, heightObj);
        }
    }

    private void applyFontStyleEdit(XWPFDocument doc, EditableRegion region, Map<String, Object> edits) {
        // 从 region id 提取字体样式索引
        int index = extractIndex(region.getId(), "font-");

        // 遍历文档段落，应用字体样式修改
        int fontCount = 0;
        for (XWPFParagraph para : doc.getParagraphs()) {
            for (XWPFRun run : para.getRuns()) {
                String text = run.getText(0);
                // 跳过占位符 run
                if (text != null && text.contains("{{")) continue;

                fontCount++;
                if (fontCount == index) {
                    applyRunStyleEdits(run, edits);
                    return;
                }
            }
        }
    }

    private void applyTableStyleEdit(XWPFDocument doc, EditableRegion region, Map<String, Object> edits) {
        int index = extractIndex(region.getId(), "table-");
        List<XWPFTable> tables = doc.getTables();
        if (index < 1 || index > tables.size()) return;

        XWPFTable table = tables.get(index - 1);

        // 表头字体样式
        if (table.getNumberOfRows() > 0) {
            XWPFTableRow firstRow = table.getRow(0);
            for (XWPFTableCell cell : firstRow.getTableCells()) {
                for (XWPFParagraph para : cell.getParagraphs()) {
                    for (XWPFRun run : para.getRuns()) {
                        applyRunStyleEdits(run, edits, "header");
                    }
                }
                // 表头背景色
                Object bgColor = edits.get("headerBgColor");
                if (bgColor != null) {
                    cell.setColor(bgColor.toString().replace("#", ""));
                }
            }
        }
    }

    private void applyPageNumberEdit(XWPFDocument doc, EditableRegion region, Map<String, Object> edits) {
        Object enabled = edits.get("enabled");
        if (enabled != null && "false".equals(enabled.toString())) {
            // 移除页码字段：遍历页脚，删除包含 fldChar 的 run
            for (XWPFFooter footer : doc.getFooterList()) {
                for (XWPFParagraph para : footer.getParagraphs()) {
                    List<XWPFRun> runsToRemove = new java.util.ArrayList<>();
                    for (XWPFRun run : para.getRuns()) {
                        if (!run.getCTR().getFldCharList().isEmpty()
                                || !run.getCTR().getInstrTextList().isEmpty()) {
                            runsToRemove.add(run);
                        }
                    }
                    for (XWPFRun run : runsToRemove) {
                        para.removeRun(para.getRuns().indexOf(run));
                    }
                }
            }
        }
    }

    /**
     * 应用 Run 级别的样式修改。
     */
    private void applyRunStyleEdits(XWPFRun run, Map<String, Object> edits) {
        applyRunStyleEdits(run, edits, "");
    }

    private void applyRunStyleEdits(XWPFRun run, Map<String, Object> edits, String prefix) {
        String fontFamilyKey = prefix.isEmpty() ? "fontFamily" : prefix + "FontFamily";
        String fontSizeKey = prefix.isEmpty() ? "fontSize" : prefix + "FontSize";
        String boldKey = prefix.isEmpty() ? "bold" : prefix + "Bold";
        String italicKey = prefix.isEmpty() ? "italic" : prefix + "Italic";

        Object fontFamily = edits.get(fontFamilyKey);
        if (fontFamily != null) {
            run.setFontFamily(fontFamily.toString());
        }

        Object fontSize = edits.get(fontSizeKey);
        if (fontSize != null) {
            run.setFontSize(Integer.parseInt(fontSize.toString()));
        }

        Object bold = edits.get(boldKey);
        if (bold != null) {
            run.setBold(Boolean.parseBoolean(bold.toString()));
        }

        Object italic = edits.get(italicKey);
        if (italic != null) {
            run.setItalic(Boolean.parseBoolean(italic.toString()));
        }
    }

    /**
     * 清除段落中非占位符的 run 文本。
     */
    private void clearNonPlaceholderRuns(XWPFParagraph para) {
        for (XWPFRun run : para.getRuns()) {
            String text = run.getText(0);
            if (text != null && !text.contains("{{")) {
                run.setText("", 0);
            }
        }
    }

    /**
     * 从 region id 中提取索引数字。
     */
    private int extractIndex(String id, String prefix) {
        try {
            return Integer.parseInt(id.substring(prefix.length()));
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
