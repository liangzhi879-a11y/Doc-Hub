package com.dochub.domain.template;

/**
 * 模板类别元数据（值对象）。
 * 如 "contract"(合同)、"report"(报表)、"certification"(高企认定)。
 */
public class TemplateCategory {

    /** 类别编码，如 "contract" */
    private final String code;
    /** 类别名称，如 "合同" */
    private final String name;
    /** 类别描述 */
    private final String description;
    /** 默认模板类型，如 "word" 或 "excel" */
    private final String defaultTemplateType;

    public TemplateCategory(String code, String name, String description, String defaultTemplateType) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.defaultTemplateType = defaultTemplateType;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getDefaultTemplateType() {
        return defaultTemplateType;
    }
}
