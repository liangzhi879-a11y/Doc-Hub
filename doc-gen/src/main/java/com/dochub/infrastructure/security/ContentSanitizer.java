package com.dochub.infrastructure.security;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * 内容净化器。
 * 对用户输入数据进行 HTML 转义，防止 XSS 注入。
 * 保留占位符语法 {{...}} 不被转义。
 */
@Component
public class ContentSanitizer {

    // 匹配 HTML 特殊字符
    private static final Pattern HTML_SPECIAL = Pattern.compile("[&<>\"']");

    // 匹配脚本相关关键字（用于检测潜在恶意内容）
    private static final Pattern SCRIPT_PATTERN = Pattern.compile(
            "<\\s*script|javascript:|on\\w+\\s*=|<\\s*iframe|<\\s*object|<\\s*embed",
            Pattern.CASE_INSENSITIVE
    );

    /**
     * 净化字符串值。
     * HTML 转义特殊字符，保留占位符语法。
     */
    public String sanitize(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }

        // 检测并记录潜在恶意内容
        if (SCRIPT_PATTERN.matcher(value).find()) {
            throw new SecurityViolationException("输入内容包含潜在恶意脚本");
        }

        // HTML 转义
        return escapeHtml(value);
    }

    /**
     * 递归净化 Map 中的所有字符串值。
     * 返回新 Map，不修改原 Map（兼容不可变 Map）。
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> sanitize(Map<String, Object> data) {
        if (data == null) return null;

        Map<String, Object> result = new java.util.LinkedHashMap<>(data.size());
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String strValue) {
                result.put(entry.getKey(), sanitize(strValue));
            } else if (value instanceof Map mapValue) {
                result.put(entry.getKey(), sanitize(mapValue));
            } else {
                result.put(entry.getKey(), value);
            }
        }
        return result;
    }

    /**
     * HTML 转义。
     */
    private String escapeHtml(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
