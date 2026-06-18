package com.dochub.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.dochub.domain.exception.FieldError;
import com.dochub.domain.exception.SchemaValidationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

/**
 * JSON Schema 数据校验器。
 * 基于 com.networknt:json-schema-validator，在渲染前校验输入数据。
 */
@Component
public class SchemaValidator {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 校验数据是否符合 JSON Schema。
     *
     * @param schemaJson JSON Schema 字符串
     * @param data       待校验数据（Map 形式）
     * @throws SchemaValidationException 校验失败时抛出，包含字段级错误
     */
    public void validate(String schemaJson, Map<String, Object> data) {
        JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V7);
        JsonSchema schema = factory.getSchema(schemaJson);
        JsonNode dataNode = objectMapper.valueToTree(data);

        var errors = schema.validate(dataNode);
        if (!errors.isEmpty()) {
            List<FieldError> fieldErrors = new ArrayList<>();
            for (ValidationMessage vm : errors) {
                fieldErrors.add(toFieldError(vm, data));
            }
            throw new SchemaValidationException(
                    "数据校验失败，共 " + fieldErrors.size() + " 个错误",
                    fieldErrors);
        }
    }

    /**
     * 将 json-schema-validator 的 ValidationMessage 转为中文友好的 FieldError。
     */
    private FieldError toFieldError(ValidationMessage vm, Map<String, Object> data) {
        // getInstanceLocation() 返回 JsonNodePath，如 "/name"、"/amount"
        String path = vm.getInstanceLocation().toString();
        // 去掉 "/" 前缀，如 "/name" → "name"
        String field = path.startsWith("/") ? path.substring(1) : path;
        // 对于 required 错误，字段名在 getProperty() 中
        if ("required".equals(vm.getType()) && vm.getProperty() != null) {
            field = vm.getProperty();
        }
        // 将 JSON Pointer 的 "/" 替换为 "."，如 "/address/city" → "address.city"
        field = field.replace("/", ".");
        Object rejectedValue = getNestedValue(data, field);
        String message = translateMessage(vm, field);
        return new FieldError(field, message, rejectedValue);
    }

    /**
     * 将校验错误转为中文友好提示。
     */
    private String translateMessage(ValidationMessage vm, String field) {
        String keyword = vm.getType();
        return switch (keyword) {
            case "required" -> "必填字段 '" + extractRequiredField(vm) + "' 缺失";
            case "type" -> "字段 '" + field + "' 类型错误，期望 " + (vm.getArguments().length > 0
                    ? vm.getArguments()[vm.getArguments().length - 1]
                    : vm.getMessage());
            case "minimum" -> "字段 '" + field + "' 值过小";
            case "maximum" -> "字段 '" + field + "' 值过大";
            case "minLength" -> "字段 '" + field + "' 长度不足";
            case "maxLength" -> "字段 '" + field + "' 长度超出";
            case "pattern" -> "字段 '" + field + "' 格式不匹配";
            case "enum" -> "字段 '" + field + "' 值不在允许范围内";
            default -> "字段 '" + field + "' 校验失败：" + vm.getMessage();
        };
    }

    /**
     * 从 required 错误中提取缺失的字段名。
     * getProperty() 返回缺失的属性名，getArguments() 中最后一个元素也是字段名。
     */
    private String extractRequiredField(ValidationMessage vm) {
        if (vm.getProperty() != null && !vm.getProperty().isEmpty()) {
            return vm.getProperty();
        }
        if (vm.getArguments() != null && vm.getArguments().length > 0) {
            return vm.getArguments()[vm.getArguments().length - 1].toString();
        }
        return vm.getInstanceLocation().toString().replace("/", ".");
    }

    /**
     * 从 Map 中按点分路径取值，如 "address.city"。
     */
    @SuppressWarnings("unchecked")
    private Object getNestedValue(Map<String, Object> data, String field) {
        if (data == null) return null;
        String[] parts = field.split("\\.");
        Object current = data;
        for (String part : parts) {
            if (current instanceof Map) {
                current = ((Map<String, Object>) current).get(part);
            } else {
                return null;
            }
        }
        return current;
    }
}
