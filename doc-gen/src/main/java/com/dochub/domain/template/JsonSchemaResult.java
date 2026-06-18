package com.dochub.domain.template;

import java.util.List;

/**
 * Schema 提取结果。
 * 包含从模板中提取的 JSON Schema 字符串和占位符列表。
 */
public class JsonSchemaResult {

    /** JSON Schema 字符串 */
    private final String schemaJson;
    /** 提取的占位符信息列表 */
    private final List<PlaceholderInfo> placeholders;

    public JsonSchemaResult(String schemaJson, List<PlaceholderInfo> placeholders) {
        this.schemaJson = schemaJson;
        this.placeholders = placeholders;
    }

    public String getSchemaJson() {
        return schemaJson;
    }

    public List<PlaceholderInfo> getPlaceholders() {
        return placeholders;
    }
}
