package com.dochub.domain.exception;

/**
 * 模板引擎未找到异常。
 * 当根据模板类型无法路由到对应引擎实现时抛出。
 */
public class TemplateEngineNotFoundException extends DocHubException {

    public TemplateEngineNotFoundException(String message) {
        super("TEMPLATE_ENGINE_NOT_FOUND", message);
    }

    public TemplateEngineNotFoundException(String message, Throwable cause) {
        super("TEMPLATE_ENGINE_NOT_FOUND", message, cause);
    }
}
