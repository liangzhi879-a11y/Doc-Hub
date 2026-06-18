package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 模板选项 DTO（给 Dify 等外部系统使用）。
 */
@Schema(description = "模板选项")
public class TemplateOption {

    @Schema(description = "选项值（模板 ID）", example = "tpl_001")
    private String value;

    @Schema(description = "选项标签（模板名称）", example = "劳动合同模板")
    private String label;

    public TemplateOption() {
    }

    public TemplateOption(String value, String label) {
        this.value = value;
        this.label = label;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
