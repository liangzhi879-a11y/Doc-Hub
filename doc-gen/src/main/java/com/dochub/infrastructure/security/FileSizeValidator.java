package com.dochub.infrastructure.security;

import org.springframework.stereotype.Component;

/**
 * 文件大小校验器。
 * 限制模板上传和产物生成的大小。
 */
@Component
public class FileSizeValidator {

    private final SecurityProperties properties;

    public FileSizeValidator(SecurityProperties properties) {
        this.properties = properties;
    }

    /**
     * 校验模板文件大小。
     *
     * @param fileSize 文件字节数
     * @throws SecurityViolationException 如果超过限制
     */
    public void validateTemplateSize(long fileSize) {
        long maxBytes = properties.getTemplate().getMaxSizeMb() * 1024L * 1024L;
        if (fileSize > maxBytes) {
            throw new SecurityViolationException(String.format(
                    "模板文件大小 %d bytes 超过限制 %d MB",
                    fileSize, properties.getTemplate().getMaxSizeMb()));
        }
    }

    /**
     * 校验生成产物大小。
     *
     * @param fileSize 文件字节数
     * @throws SecurityViolationException 如果超过限制
     */
    public void validateOutputSize(long fileSize) {
        long maxBytes = properties.getOutput().getMaxSizeMb() * 1024L * 1024L;
        if (fileSize > maxBytes) {
            throw new SecurityViolationException(String.format(
                    "生成产物大小 %d bytes 超过限制 %d MB",
                    fileSize, properties.getOutput().getMaxSizeMb()));
        }
    }
}
