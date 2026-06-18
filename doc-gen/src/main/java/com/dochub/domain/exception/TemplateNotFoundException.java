package com.dochub.domain.exception;

/**
 * 模板未找到异常。
 * 当根据标识查找模板但不存在时抛出。
 */
public class TemplateNotFoundException extends DocHubException {

    public TemplateNotFoundException(String message) {
        super("TEMPLATE_NOT_FOUND", message);
    }

    public TemplateNotFoundException(String message, Throwable cause) {
        super("TEMPLATE_NOT_FOUND", message, cause);
    }
}
