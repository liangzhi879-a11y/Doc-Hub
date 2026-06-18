package com.dochub.infrastructure.engine.function;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.dochub.domain.template.RenderFunction;

/**
 * 金额中文大写渲染函数。
 * 管道语法：{{amount | money:'upper'}}
 * 将数字金额转为中文大写，如 1234.56 → "壹仟贰佰叁拾肆元伍角陆分"。
 */
@Component
public class MoneyUpperFunction implements RenderFunction {

    /** 大写数字 */
    private static final String[] UPPER_DIGITS = {
            "零", "壹", "贰", "叁", "肆", "伍", "陆", "柒", "捌", "玖"
    };

    /** 小写数字 */
    private static final String[] LOWER_DIGITS = {
            "〇", "一", "二", "三", "四", "五", "六", "七", "八", "九"
    };

    /** 整数位单位 */
    private static final String[] INTEGER_UNITS = {
            "", "拾", "佰", "仟", "万", "拾", "佰", "仟", "亿",
            "拾", "佰", "仟", "兆"
    };

    @Override
    public String getName() {
        return "money";
    }

    @Override
    public Object apply(Object value, String arg) {
        if (value == null) {
            return null;
        }

        boolean useUpper = !"lower".equalsIgnoreCase(arg);
        String[] digits = useUpper ? UPPER_DIGITS : LOWER_DIGITS;
        String yuan = useUpper ? "元" : "元";
        String jiao = useUpper ? "角" : "角";
        String fen = useUpper ? "分" : "分";
        String zheng = useUpper ? "整" : "整";

        BigDecimal amount;
        if (value instanceof BigDecimal bd) {
            amount = bd;
        } else if (value instanceof Number number) {
            amount = new BigDecimal(number.toString());
        } else if (value instanceof String str) {
            try {
                amount = new BigDecimal(str.trim());
            } catch (NumberFormatException e) {
                return value;
            }
        } else {
            return value;
        }

        // 负数处理
        boolean negative = amount.compareTo(BigDecimal.ZERO) < 0;
        amount = amount.abs();

        // 分离整数和小数部分
        BigDecimal[] parts = amount.setScale(2, java.math.RoundingMode.HALF_UP)
                .divideAndRemainder(BigDecimal.ONE);
        long integerPart = parts[0].longValue();
        int fenPart = parts[1].movePointRight(2).intValue();

        int jiaoValue = fenPart / 10;
        int fenValue = fenPart % 10;

        StringBuilder result = new StringBuilder();
        if (negative) {
            result.append("负");
        }

        // 整数部分为零
        if (integerPart == 0) {
            result.append(digits[0]).append(yuan);
        } else {
            result.append(convertIntegerPart(integerPart, digits, yuan));
        }

        // 小数部分
        if (jiaoValue == 0 && fenValue == 0) {
            result.append(zheng);
        } else {
            if (jiaoValue > 0) {
                result.append(digits[jiaoValue]).append(jiao);
            } else if (integerPart > 0) {
                // 角为零但整数部分不为零，补"零"
                result.append(digits[0]);
            }
            if (fenValue > 0) {
                result.append(digits[fenValue]).append(fen);
            }
        }

        return result.toString();
    }

    /**
     * 转换整数部分为中文大写。
     */
    private String convertIntegerPart(long num, String[] digits, String yuan) {
        if (num == 0) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        String numStr = Long.toString(num);
        int len = numStr.length();

        boolean lastWasZero = false;
        for (int i = 0; i < len; i++) {
            int digit = numStr.charAt(i) - '0';
            int unitIndex = len - 1 - i;

            if (digit == 0) {
                lastWasZero = true;
                // 万、亿位即使为零也要输出单位
                if (unitIndex == 4 || unitIndex == 8) {
                    sb.append(INTEGER_UNITS[unitIndex]);
                    lastWasZero = false;
                }
            } else {
                if (lastWasZero) {
                    sb.append(digits[0]);
                    lastWasZero = false;
                }
                sb.append(digits[digit]).append(INTEGER_UNITS[unitIndex]);
            }
        }

        sb.append(yuan);
        return sb.toString();
    }
}
