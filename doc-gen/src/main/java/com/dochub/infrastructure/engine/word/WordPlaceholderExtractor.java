package com.dochub.infrastructure.engine.word;

import com.dochub.domain.template.PlaceholderInfo;
import org.apache.poi.xwpf.usermodel.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Word 占位符提取器。
 * <p>
 * 遍历 Word 文档中的段落、表格、页眉页脚，
 * 使用正则匹配 {{placeholder}} 和 {{placeholder | fn:'arg'}} 格式的占位符，
 * 返回去重后的占位符信息列表。
 */
public class WordPlaceholderExtractor {

    /** 匹配 {{xxx}} 或 {{xxx | fn:'arg'}} 格式，提取管道前的名称 */
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{\\s*([^|}\\s]+)\\s*(?:\\|[^}]*)?\\}\\}");

    /**
     * 从 Word 模板字节数据中提取占位符。
     *
     * @param templateData 模板文件字节数据
     * @return 去重后的占位符信息列表
     */
    public List<PlaceholderInfo> extract(byte[] templateData) {
        // 使用 name 做去重，保留首次出现的位置
        Map<String, PlaceholderInfo> seen = new LinkedHashMap<>();

        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(templateData))) {
            // 遍历段落
            for (int i = 0; i < doc.getParagraphs().size(); i++) {
                XWPFParagraph para = doc.getParagraphs().get(i);
                String path = "段落" + (i + 1);
                extractFromText(para.getText(), path, seen);
            }

            // 遍历表格
            for (int t = 0; t < doc.getTables().size(); t++) {
                XWPFTable table = doc.getTables().get(t);
                String tablePath = "表格" + (t + 1);
                for (int r = 0; r < table.getNumberOfRows(); r++) {
                    XWPFTableRow row = table.getRow(r);
                    for (int c = 0; c < row.getTableCells().size(); c++) {
                        XWPFTableCell cell = row.getTableCells().get(c);
                        String cellPath = tablePath + "第" + (r + 1) + "行第" + (c + 1) + "列";
                        // 单元格内段落
                        for (XWPFParagraph para : cell.getParagraphs()) {
                            extractFromText(para.getText(), cellPath, seen);
                        }
                    }
                }
            }

            // 遍历页眉
            for (int h = 0; h < doc.getHeaderList().size(); h++) {
                XWPFHeader header = doc.getHeaderList().get(h);
                String headerPath = "页眉" + (h + 1);
                for (XWPFParagraph para : header.getParagraphs()) {
                    extractFromText(para.getText(), headerPath, seen);
                }
                for (XWPFTable table : header.getTables()) {
                    extractFromTable(table, headerPath, seen);
                }
            }

            // 遍历页脚
            for (int f = 0; f < doc.getFooterList().size(); f++) {
                XWPFFooter footer = doc.getFooterList().get(f);
                String footerPath = "页脚" + (f + 1);
                for (XWPFParagraph para : footer.getParagraphs()) {
                    extractFromText(para.getText(), footerPath, seen);
                }
                for (XWPFTable table : footer.getTables()) {
                    extractFromTable(table, footerPath, seen);
                }
            }

        } catch (IOException e) {
            throw new com.dochub.domain.exception.RenderException("读取Word模板失败", e);
        }

        return new ArrayList<>(seen.values());
    }

    /**
     * 从文本中提取占位符并加入去重 Map。
     */
    private void extractFromText(String text, String path, Map<String, PlaceholderInfo> seen) {
        if (text == null || text.isBlank()) {
            return;
        }
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
        while (matcher.find()) {
            String name = matcher.group(1).trim();
            if (!seen.containsKey(name)) {
                String type = inferType(name);
                seen.put(name, new PlaceholderInfo(name, type, path));
            }
        }
    }

    /**
     * 从表格中提取占位符（用于页眉页脚中的表格）。
     */
    private void extractFromTable(XWPFTable table, String parentPath, Map<String, PlaceholderInfo> seen) {
        for (int r = 0; r < table.getNumberOfRows(); r++) {
            XWPFTableRow row = table.getRow(r);
            for (int c = 0; c < row.getTableCells().size(); c++) {
                XWPFTableCell cell = row.getTableCells().get(c);
                String cellPath = parentPath + "第" + (r + 1) + "行第" + (c + 1) + "列";
                for (XWPFParagraph para : cell.getParagraphs()) {
                    extractFromText(para.getText(), cellPath, seen);
                }
            }
        }
    }

    /**
     * 根据命名约定推测占位符类型。
     */
    static String inferType(String name) {
        String lower = name.toLowerCase(Locale.ROOT);

        // 数值类型
        if (lower.contains("count") || lower.contains("amount") || lower.contains("qty")
                || lower.contains("number") || lower.contains("price") || lower.contains("total")
                || lower.contains("fee") || lower.contains("rate")) {
            return "number";
        }

        // 数组类型
        if (lower.contains("list") || lower.contains("items") || lower.contains("rows")
                || lower.contains("details") || lower.contains("records")) {
            return "array";
        }

        // 日期时间类型
        if (lower.contains("date") || lower.contains("time")) {
            return "string";
        }

        // 图片类型
        if (lower.contains("image") || lower.contains("logo") || lower.contains("photo")
                || lower.contains("picture") || lower.contains("sign")) {
            return "string";
        }

        // 默认字符串
        return "string";
    }
}
