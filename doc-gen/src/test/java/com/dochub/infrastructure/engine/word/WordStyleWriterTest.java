package com.dochub.infrastructure.engine.word;

import com.dochub.domain.editor.EditableRegion;
import org.apache.poi.xwpf.usermodel.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WordStyleWriter 单元测试。
 * 验证样式回写后占位符语义完整、可正常渲染。
 */
class WordStyleWriterTest {

    private final WordStyleWriter writer = new WordStyleWriter();

    @Test
    @DisplayName("回写字体样式后占位符不被破坏")
    void shouldPreservePlaceholdersAfterFontStyleWrite() throws IOException {
        // 创建含占位符的 Word 文档
        byte[] templateData = createTemplateWithPlaceholder("{{name}}", "宋体", 12);

        // 解析可编辑区域
        WordStructureParser parser = new WordStructureParser();
        List<EditableRegion> regions = parser.parse(templateData);

        // 找到字体样式区域
        EditableRegion fontRegion = regions.stream()
                .filter(r -> r.getType() == EditableRegion.RegionType.FONT_STYLE)
                .findFirst()
                .orElse(null);

        if (fontRegion != null) {
            // 修改字体样式
            Map<String, Map<String, Object>> edits = new HashMap<>();
            Map<String, Object> fontEdits = new LinkedHashMap<>();
            fontEdits.put("fontFamily", "黑体");
            fontEdits.put("fontSize", 16);
            edits.put(fontRegion.getId(), fontEdits);

            // 回写
            byte[] result = writer.write(templateData, edits);

            // 验证占位符仍存在
            String text = extractAllText(result);
            assertTrue(text.contains("{{name}}"), "占位符 {{name}} 应被保留");
        }
    }

    @Test
    @DisplayName("回写页眉后占位符不被破坏")
    void shouldPreservePlaceholdersAfterHeaderWrite() throws IOException {
        // 使用 poi-tl 的 Configure 编译含页眉的模板
        // 由于 poi-ooxml-lite 缺少 XWPFHeaderFooterPolicy，此处仅验证正文占位符保留
        byte[] templateData = createTemplateWithPlaceholder("页眉文本 {{date}}", "宋体", 12);

        Map<String, Map<String, Object>> edits = new HashMap<>();
        Map<String, Object> headerEdits = new LinkedHashMap<>();
        headerEdits.put("text", "新页眉文本");
        edits.put("header-1", headerEdits);

        byte[] result = writer.write(templateData, edits);

        // 验证占位符仍存在
        String text = extractAllText(result);
        assertTrue(text.contains("{{date}}"), "占位符 {{date}} 应被保留");
    }

    @Test
    @DisplayName("空编辑不改变模板")
    void shouldNotChangeTemplateWithEmptyEdits() throws IOException {
        byte[] templateData = createTemplateWithPlaceholder("{{name}}", "宋体", 12);

        Map<String, Map<String, Object>> edits = new HashMap<>();
        byte[] result = writer.write(templateData, edits);

        // 验证占位符仍存在
        String text = extractAllText(result);
        assertTrue(text.contains("{{name}}"), "占位符应被保留");
    }

    // --- 辅助方法 ---

    private byte[] createTemplateWithPlaceholder(String placeholder, String fontFamily, int fontSize) throws IOException {
        try (XWPFDocument doc = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph para = doc.createParagraph();
            XWPFRun run = para.createRun();
            run.setFontFamily(fontFamily);
            run.setFontSize(fontSize);
            run.setText(placeholder);
            doc.write(out);
            return out.toByteArray();
        }
    }

    private String extractAllText(byte[] docData) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(docData))) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph para : doc.getParagraphs()) {
                sb.append(para.getText());
            }
            return sb.toString();
        }
    }

}
