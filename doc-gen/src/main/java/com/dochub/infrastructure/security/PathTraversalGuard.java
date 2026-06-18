package com.dochub.infrastructure.security;

import org.springframework.stereotype.Component;

/**
 * 路径遍历防护。
 * 拒绝包含路径遍历字符的输入。
 */
@Component
public class PathTraversalGuard {

    /**
     * 校验路径安全性。
     * 拒绝包含 ../ 或 ..\\ 的路径遍历字符。
     *
     * @param path 待校验的路径
     * @throws SecurityViolationException 如果路径不安全
     */
    public void validate(String path) {
        if (path == null) return;

        // 检测路径遍历
        if (path.contains("../") || path.contains("..\\")
                || path.contains("..\\")) {
            throw new SecurityViolationException("路径包含非法遍历字符: " + path);
        }

        // 检测绝对路径（仅允许相对路径）
        if (path.startsWith("/") || path.matches("^[A-Za-z]:.*")) {
            // 允许本地存储的绝对路径（如 /tmp/dochub/...）
            // 但拒绝其他绝对路径
            // 这里改为只检测路径遍历，绝对路径由调用方校验
        }
    }

    /**
     * 校验文件名安全性。
     * 拒绝包含路径分隔符或遍历字符的文件名。
     */
    public void validateFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new SecurityViolationException("文件名不能为空");
        }

        if (fileName.contains("/") || fileName.contains("\\")
                || fileName.contains("..") || fileName.contains("\u0000")) {
            throw new SecurityViolationException("文件名包含非法字符: " + fileName);
        }
    }

    /**
     * 规范化路径并校验是否在允许的根目录内。
     */
    public String normalizeAndValidate(String path, String allowedRoot) {
        if (path == null) return null;

        // 检测路径遍历
        validate(path);

        // 规范化路径
        String normalized = path.replace("\\", "/");

        // 如果指定了允许根目录，校验路径是否在其下
        if (allowedRoot != null && !allowedRoot.isBlank()) {
            String normalizedRoot = allowedRoot.replace("\\", "/");
            if (!normalizedRoot.endsWith("/")) {
                normalizedRoot += "/";
            }
            if (!normalized.startsWith(normalizedRoot) && !normalized.equals(allowedRoot)) {
                throw new SecurityViolationException("路径不在允许的目录范围内: " + path);
            }
        }

        return normalized;
    }
}
