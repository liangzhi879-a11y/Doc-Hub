package com.dochub.domain.template;

import java.time.LocalDateTime;

/**
 * 模板描述符。
 * 描述一个已注册模板的元数据。
 */
public class TemplateDescriptor {

    /** 模板唯一标识 */
    private final String id;
    /** 模板名称 */
    private final String name;
    /** 模板类型：word / excel */
    private final String type;
    /** 所属类别编码 */
    private final String categoryCode;
    /** 模板对应的 JSON Schema */
    private final String schemaJson;
    /** 创建时间 */
    private final LocalDateTime createdAt;
    /** 更新时间 */
    private final LocalDateTime updatedAt;

    public TemplateDescriptor(String id, String name, String type, String categoryCode,
                              String schemaJson, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.categoryCode = categoryCode;
        this.schemaJson = schemaJson;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public String getSchemaJson() {
        return schemaJson;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
