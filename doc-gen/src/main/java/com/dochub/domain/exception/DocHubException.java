package com.dochub.domain.exception;

/**
 * 文枢平台异常基类。
 * <p>
 * 所有自定义异常继承此类，必须携带错误码，便于前端国际化与日志检索。
 */
public abstract class DocHubException extends RuntimeException {

    private final String errorCode;

    protected DocHubException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    protected DocHubException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
