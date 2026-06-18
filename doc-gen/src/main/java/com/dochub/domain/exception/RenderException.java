package com.dochub.domain.exception;

/**
 * 渲染异常。
 * 当模板渲染过程中发生错误时抛出。
 */
public class RenderException extends DocHubException {

    public RenderException(String message) {
        super("RENDER_ERROR", message);
    }

    public RenderException(String message, Throwable cause) {
        super("RENDER_ERROR", message, cause);
    }
}
