package com.dochub.domain.exception;

/**
 * 字段级错误详情。
 * 用于 SchemaValidationException 中记录具体哪个字段校验失败。
 */
public class FieldError {

    private final String field;
    private final String message;
    private final Object rejectedValue;

    public FieldError(String field, String message, Object rejectedValue) {
        this.field = field;
        this.message = message;
        this.rejectedValue = rejectedValue;
    }

    public String getField() {
        return field;
    }

    public String getMessage() {
        return message;
    }

    public Object getRejectedValue() {
        return rejectedValue;
    }
}
