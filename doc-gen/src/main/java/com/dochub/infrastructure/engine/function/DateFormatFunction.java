package com.dochub.infrastructure.engine.function;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;

import org.springframework.stereotype.Component;

import com.dochub.domain.template.RenderFunction;

/**
 * 日期格式化渲染函数。
 * 管道语法：{{date | format:'yyyy-MM-dd'}}
 */
@Component
public class DateFormatFunction implements RenderFunction {

    private static final String DEFAULT_PATTERN = "yyyy-MM-dd";

    @Override
    public String getName() {
        return "format";
    }

    @Override
    public Object apply(Object value, String arg) {
        if (value == null) {
            return null;
        }
        String pattern = (arg != null && !arg.isBlank()) ? arg : DEFAULT_PATTERN;
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);

        // Date 类型
        if (value instanceof Date date) {
            LocalDate localDate = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            return localDate.format(formatter);
        }

        // LocalDate 类型
        if (value instanceof LocalDate localDate) {
            return localDate.format(formatter);
        }

        // Long 类型（时间戳毫秒）
        if (value instanceof Long timestamp) {
            LocalDate localDate = new Date(timestamp).toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            return localDate.format(formatter);
        }

        // Number 类型（兼容 Integer 等数字时间戳）
        if (value instanceof Number number) {
            LocalDate localDate = new Date(number.longValue()).toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            return localDate.format(formatter);
        }

        // String 类型 → 尝试解析再格式化
        if (value instanceof String str) {
            if (str.isBlank()) {
                return str;
            }
            // 尝试多种常见格式解析
            LocalDate parsed = tryParse(str);
            if (parsed != null) {
                return parsed.format(formatter);
            }
            // 解析失败，原样返回
            return str;
        }

        return value;
    }

    /**
     * 尝试用多种常见格式解析日期字符串。
     */
    private LocalDate tryParse(String str) {
        String[] patterns = {
                "yyyy-MM-dd", "yyyy/MM/dd", "yyyy年MM月dd日",
                "yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm:ss",
                "yyyyMMdd"
        };
        for (String p : patterns) {
            try {
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern(p);
                if (p.contains("HH")) {
                    // 带时间的格式，先解析为 LocalDateTime 再取日期
                    return java.time.LocalDateTime.parse(str, fmt).toLocalDate();
                }
                return LocalDate.parse(str, fmt);
            } catch (DateTimeParseException ignored) {
                // 尝试下一种格式
            }
        }
        return null;
    }
}
