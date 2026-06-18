package com.dochub.infrastructure.security;

/**
 * 安全违规异常。
 * 用于内容净化、路径遍历、文件大小限制等安全校验失败场景。
 */
public class SecurityViolationException extends RuntimeException {

    public SecurityViolationException(String message) {
        super(message);
    }

    public SecurityViolationException(String message, Throwable cause) {
        super(message, cause);
    }
}
