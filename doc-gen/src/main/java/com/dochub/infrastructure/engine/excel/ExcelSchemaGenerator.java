package com.dochub.infrastructure.engine.excel;

import com.dochub.domain.template.PlaceholderInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Excel Schema 生成器。
 * <p>
 * 接收占位符列表，生成 JSON Schema。
 * 列表占位符生成 array 类型，items 为 object；
 * 单值占位符按命名约定推测类型。
 */
public class ExcelSchemaGenerator {

    private static final Logger log = LoggerFactory.getLogger(ExcelSchemaGenerator.class);

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 根据占位符列表生成 JSON Schema 字符串。
     *
     * @param placeholders 占位符信息列表
     * @return JSON Schema 字符串
     */
    public String generate(List<PlaceholderInfo> placeholders) {
        ObjectNode schemaRoot = OBJECT_MAPPER.createObjectNode();
        schemaRoot.put("$schema", "http://json-schema.org/draft-07/schema#");
        schemaRoot.put("type", "object");

        ObjectNode properties = schemaRoot.putObject("properties");
        List<String> requiredList = new java.util.ArrayList<>();

        // 按列表名分组，收集列表字段
        // key: listName, value: Map<fieldName, fieldType>
        Map<String, Map<String, String>> listGroups = new LinkedHashMap<>();

        for (PlaceholderInfo placeholder : placeholders) {
            String name = placeholder.getName();

            if ("array".equals(placeholder.getType())) {
                // 列表占位符：name 格式为 "listName.fieldName"
                int dotIndex = name.indexOf('.');
                if (dotIndex > 0) {
                    String listName = name.substring(0, dotIndex);
                    String fieldName = name.substring(dotIndex + 1);
                    // 列表项字段类型推测：count/amount → number，其余 → string
                    String fieldType = inferListItemType(fieldName);
                    listGroups.computeIfAbsent(listName, k -> new LinkedHashMap<>())
                            .put(fieldName, fieldType);
                }
            } else {
                // 单值占位符
                ObjectNode propNode = properties.putObject(name);
                propNode.put("type", placeholder.getType());
                propNode.put("description", "占位符 " + name);
                requiredList.add(name);
            }
        }

        // 生成列表类型的属性
        for (Map.Entry<String, Map<String, String>> entry : listGroups.entrySet()) {
            String listName = entry.getKey();
            Map<String, String> fields = entry.getValue();

            ObjectNode arrayNode = properties.putObject(listName);
            arrayNode.put("type", "array");
            ObjectNode itemsNode = arrayNode.putObject("items");
            itemsNode.put("type", "object");
            ObjectNode itemsProps = itemsNode.putObject("properties");
            List<String> itemRequired = new java.util.ArrayList<>();

            for (Map.Entry<String, String> field : fields.entrySet()) {
                ObjectNode fieldNode = itemsProps.putObject(field.getKey());
                fieldNode.put("type", field.getValue());
                fieldNode.put("description", "列表项字段 " + field.getKey());
                itemRequired.add(field.getKey());
            }

            ArrayNode itemRequiredNode = itemsNode.putArray("required");
            itemRequired.forEach(itemRequiredNode::add);
            requiredList.add(listName);
        }

        // 设置 required
        if (!requiredList.isEmpty()) {
            ArrayNode requiredNode = schemaRoot.putArray("required");
            requiredList.forEach(requiredNode::add);
        }

        try {
            return OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(schemaRoot);
        } catch (Exception e) {
            log.error("生成 JSON Schema 失败", e);
            return "{}";
        }
    }

    /**
     * 推测列表项字段类型。
     * count/amount/qty/price/total/num → number，其余 → string
     */
    private String inferListItemType(String fieldName) {
        String lower = fieldName.toLowerCase();
        if (lower.contains("count") || lower.contains("amount") || lower.contains("qty")
                || lower.contains("price") || lower.contains("total") || lower.contains("num")) {
            return "number";
        }
        return "string";
    }
}
