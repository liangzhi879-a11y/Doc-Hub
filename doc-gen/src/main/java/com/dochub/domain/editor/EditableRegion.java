package com.dochub.domain.editor;

import java.util.List;
import java.util.Map;

/**
 * 可编辑区域。
 * 描述模板中可由编辑器修改的区域及其当前样式值。
 */
public class EditableRegion {

    /** 区域类型 */
    public enum RegionType {
        /** Logo/图片 */
        IMAGE,
        /** 页眉文本 */
        HEADER,
        /** 页脚文本 */
        FOOTER,
        /** 字体样式（字体族、字号、颜色等） */
        FONT_STYLE,
        /** 段落样式（对齐、行距、缩进等） */
        PARAGRAPH_STYLE,
        /** 表格样式（边框、背景色等） */
        TABLE_STYLE,
        /** 页码 */
        PAGE_NUMBER
    }

    /** 区域唯一标识（如 "header-1", "logo-1", "font-body"） */
    private final String id;
    /** 区域类型 */
    private final RegionType type;
    /** 区域显示名称（如 "页眉", "公司Logo"） */
    private final String label;
    /** 区域在文档中的位置描述 */
    private final String path;
    /** 当前样式值（如 {"fontFamily": "宋体", "fontSize": 12, "color": "#000000"}） */
    private final Map<String, Object> currentStyle;
    /** 可修改的样式属性列表及其可选值 */
    private final Map<String, StyleOption> styleOptions;

    public EditableRegion(String id, RegionType type, String label, String path,
                          Map<String, Object> currentStyle, Map<String, StyleOption> styleOptions) {
        this.id = id;
        this.type = type;
        this.label = label;
        this.path = path;
        this.currentStyle = currentStyle;
        this.styleOptions = styleOptions;
    }

    public String getId() { return id; }
    public RegionType getType() { return type; }
    public String getLabel() { return label; }
    public String getPath() { return path; }
    public Map<String, Object> getCurrentStyle() { return currentStyle; }
    public Map<String, StyleOption> getStyleOptions() { return styleOptions; }

    /**
     * 样式属性的可选项描述。
     */
    public static class StyleOption {
        /** 属性名（如 "fontFamily", "fontSize"） */
        private final String name;
        /** 属性显示名（如 "字体", "字号"） */
        private final String label;
        /** 属性类型：text / number / color / select */
        private final String inputType;
        /** 可选值列表（select 类型使用） */
        private final List<String> options;
        /** 默认值 */
        private final Object defaultValue;

        public StyleOption(String name, String label, String inputType,
                           List<String> options, Object defaultValue) {
            this.name = name;
            this.label = label;
            this.inputType = inputType;
            this.options = options;
            this.defaultValue = defaultValue;
        }

        public String getName() { return name; }
        public String getLabel() { return label; }
        public String getInputType() { return inputType; }
        public List<String> getOptions() { return options; }
        public Object getDefaultValue() { return defaultValue; }
    }
}
