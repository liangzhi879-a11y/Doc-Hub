package com.dochub.infrastructure.engine.word;

import com.dochub.domain.template.PlaceholderInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Locale;

/**
 * JSON Schema 生成器。
 * <p>
 * 根据占位符列表，按命名约定推测字段类型，生成标准 JSON Schema Draft-07 格式。
 */
public class WordSchemaGenerator {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 根据占位符列表生成 JSON Schema 字符串。
     *
     * @param placeholders 占位符信息列表
     * @return JSON Schema 字符串（Draft-07 格式）
     */
    public String generate(List<PlaceholderInfo> placeholders) {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("$schema", "http://json-schema.org/draft-07/schema#");
        schema.put("type", "object");

        ObjectNode properties = MAPPER.createObjectNode();
        ArrayNode required = MAPPER.createArrayNode();

        for (PlaceholderInfo info : placeholders) {
            ObjectNode prop = buildPropertyNode(info);
            properties.set(info.getName(), prop);
            required.add(info.getName());
        }

        schema.set("properties", properties);
        schema.set("required", required);

        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(schema);
        } catch (Exception e) {
            throw new IllegalStateException("生成JSON Schema失败", e);
        }
    }

    /**
     * 根据占位符类型构建对应的 JSON Schema 属性节点。
     */
    private ObjectNode buildPropertyNode(PlaceholderInfo info) {
        ObjectNode prop = MAPPER.createObjectNode();
        String name = info.getName().toLowerCase(Locale.ROOT);

        switch (info.getType()) {
            case "number" -> {
                prop.put("type", "number");
            }
            case "array" -> {
                prop.put("type", "array");
                ObjectNode items = MAPPER.createObjectNode();
                items.put("type", "object");
                items.set("properties", MAPPER.createObjectNode());
                prop.set("items", items);
            }
            case "string" -> {
                prop.put("type", "string");
                // 日期时间
                if (name.contains("date") && name.contains("time")) {
                    prop.put("format", "date-time");
                } else if (name.contains("date")) {
                    prop.put("format", "date");
                } else if (name.contains("time")) {
                    prop.put("format", "date-time");
                }
                // 图片
                if (name.contains("image") || name.contains("logo")
                        || name.contains("photo") || name.contains("picture")
                        || name.contains("sign")) {
                    prop.put("format", "byte");
                    prop.put("x-doc-type", "image");
                }
            }
            default -> {
                prop.put("type", "string");
            }
        }

        return prop;
    }
}
