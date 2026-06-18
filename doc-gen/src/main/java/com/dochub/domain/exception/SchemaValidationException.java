package com.dochub.domain.exception;

import java.util.List;

/**
 * Schema 校验异常。
 * 当渲染数据与模板 Schema 不匹配时抛出，携带每个字段的校验错误详情。
 */
public class SchemaValidationException extends DocHubException {

    private final List<FieldError> fieldErrors;

    public SchemaValidationException(String message, List<FieldError> fieldErrors) {
        super("SCHEMA_VALIDATION_ERROR", message);
        this.fieldErrors = fieldErrors;
    }

    public List<FieldError> getFieldErrors() {
        return fieldErrors;
    }
}
