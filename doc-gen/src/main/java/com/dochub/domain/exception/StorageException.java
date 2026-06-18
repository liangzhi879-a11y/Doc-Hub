package com.dochub.domain.exception;

/**
 * 文档存储异常（文件不存在、读写失败等）。
 */
public class StorageException extends DocHubException {

    public StorageException(String message) {
        super("STORAGE_ERROR", message);
    }

    public StorageException(String message, Throwable cause) {
        super("STORAGE_ERROR", message, cause);
    }
}
