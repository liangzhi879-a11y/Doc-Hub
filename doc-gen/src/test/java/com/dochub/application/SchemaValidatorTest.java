package com.dochub.application;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dochub.domain.exception.FieldError;
import com.dochub.domain.exception.SchemaValidationException;

/**
 * SchemaValidator 单元测试。
 */
class SchemaValidatorTest {

    private final SchemaValidator validator = new SchemaValidator();

    private static final String SIMPLE_SCHEMA = """
            {
              "$schema": "http://json-schema.org/draft-07/schema#",
              "type": "object",
              "required": ["name", "amount"],
              "properties": {
                "name": { "type": "string" },
                "amount": { "type": "number" },
                "date": { "type": "string" }
              }
            }
            """;

    @Test
    @DisplayName("校验通过：数据完全符合 Schema")
    void validate_pass_whenDataMatchesSchema() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "测试合同");
        data.put("amount", 1234.56);
        data.put("date", "2024-01-15");

        // 不应抛出异常
        assertDoesNotThrow(() -> validator.validate(SIMPLE_SCHEMA, data));
    }

    @Test
    @DisplayName("缺失必填字段：返回字段级错误并抛出 SchemaValidationException")
    void validate_fail_whenRequiredFieldMissing() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "测试合同");
        // 缺少 amount

        SchemaValidationException ex = assertThrows(SchemaValidationException.class,
                () -> validator.validate(SIMPLE_SCHEMA, data));

        List<FieldError> errors = ex.getFieldErrors();
        assertFalse(errors.isEmpty());

        boolean hasAmountError = errors.stream()
                .anyMatch(e -> e.getField().contains("amount") || e.getMessage().contains("amount"));
        assertTrue(hasAmountError, "应包含 amount 字段的缺失错误");
    }

    @Test
    @DisplayName("类型错误：number 字段传入 string，返回字段级错误")
    void validate_fail_whenTypeMismatch() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "测试合同");
        data.put("amount", "不是数字");

        SchemaValidationException ex = assertThrows(SchemaValidationException.class,
                () -> validator.validate(SIMPLE_SCHEMA, data));

        List<FieldError> errors = ex.getFieldErrors();
        assertFalse(errors.isEmpty());

        boolean hasTypeError = errors.stream()
                .anyMatch(e -> e.getField().contains("amount") && e.getMessage().contains("类型错误"));
        assertTrue(hasTypeError, "应包含 amount 字段的类型错误");
    }

    @Test
    @DisplayName("空数据 + 有必填字段：返回所有缺失字段")
    void validate_fail_whenEmptyDataWithRequiredFields() {
        Map<String, Object> data = Collections.emptyMap();

        SchemaValidationException ex = assertThrows(SchemaValidationException.class,
                () -> validator.validate(SIMPLE_SCHEMA, data));

        List<FieldError> errors = ex.getFieldErrors();
        assertFalse(errors.isEmpty());

        // 至少应包含 name 和 amount 两个必填字段的缺失错误
        long missingCount = errors.stream()
                .filter(e -> e.getMessage().contains("缺失"))
                .count();
        assertTrue(missingCount >= 2, "应至少包含 2 个必填字段的缺失错误，实际：" + missingCount);
    }
}
