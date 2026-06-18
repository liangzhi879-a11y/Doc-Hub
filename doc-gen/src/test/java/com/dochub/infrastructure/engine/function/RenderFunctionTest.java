package com.dochub.infrastructure.engine.function;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.dochub.domain.template.RenderFunction;
import com.dochub.infrastructure.engine.function.RenderFunctionResolver.FunctionCall;
import com.dochub.infrastructure.engine.function.RenderFunctionResolver.PipedExpression;

/**
 * 渲染函数单元测试。
 */
class RenderFunctionTest {

    /**
     * 创建一个简单的 ObjectProvider，从给定的列表提供迭代。
     */
    private ObjectProvider<RenderFunction> providerFromList(List<RenderFunction> functions) {
        return new ObjectProvider<>() {
            @Override
            public RenderFunction getObject() {
                return functions.isEmpty() ? null : functions.get(0);
            }

            @Override
            public RenderFunction getObject(Object... args) {
                return getObject();
            }

            @Override
            public RenderFunction getIfAvailable() {
                return functions.isEmpty() ? null : functions.get(0);
            }

            @Override
            public RenderFunction getIfUnique() {
                return functions.size() == 1 ? functions.get(0) : null;
            }

            @Override
            public Iterator<RenderFunction> iterator() {
                return functions.iterator();
            }

            @Override
            public Stream<RenderFunction> orderedStream() {
                return functions.stream();
            }
        };
    }

    // ==================== DateFormatFunction ====================

    @Test
    @DisplayName("DateFormatFunction：Date → 格式化字符串")
    void dateFormat_withDate() {
        DateFormatFunction fn = new DateFormatFunction();
        // 2024-01-15 00:00:00 UTC+8
        Date date = Date.from(LocalDate.of(2024, 1, 15)
                .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
        String result = (String) fn.apply(date, "yyyy-MM-dd");
        assertEquals("2024-01-15", result);
    }

    @Test
    @DisplayName("DateFormatFunction：LocalDate → 格式化字符串")
    void dateFormat_withLocalDate() {
        DateFormatFunction fn = new DateFormatFunction();
        LocalDate localDate = LocalDate.of(2024, 3, 8);
        String result = (String) fn.apply(localDate, "yyyy年MM月dd日");
        assertEquals("2024年03月08日", result);
    }

    @Test
    @DisplayName("DateFormatFunction：Long 时间戳 → 格式化字符串")
    void dateFormat_withTimestamp() {
        DateFormatFunction fn = new DateFormatFunction();
        LocalDate localDate = LocalDate.of(2024, 6, 1);
        long timestamp = localDate.atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
        String result = (String) fn.apply(timestamp, "yyyy/MM/dd");
        assertEquals("2024/06/01", result);
    }

    @Test
    @DisplayName("DateFormatFunction：String → 解析再格式化")
    void dateFormat_withString() {
        DateFormatFunction fn = new DateFormatFunction();
        String result = (String) fn.apply("2024-01-15", "yyyy年MM月dd日");
        assertEquals("2024年01月15日", result);
    }

    @Test
    @DisplayName("DateFormatFunction：默认格式 yyyy-MM-dd")
    void dateFormat_defaultPattern() {
        DateFormatFunction fn = new DateFormatFunction();
        LocalDate localDate = LocalDate.of(2024, 12, 25);
        String result = (String) fn.apply(localDate, null);
        assertEquals("2024-12-25", result);
    }

    @Test
    @DisplayName("DateFormatFunction：null 值返回 null")
    void dateFormat_nullValue() {
        DateFormatFunction fn = new DateFormatFunction();
        assertNull(fn.apply(null, "yyyy-MM-dd"));
    }

    // ==================== MoneyUpperFunction ====================

    @Test
    @DisplayName("MoneyUpperFunction：数字 → 中文大写")
    void moneyUpper_withNumber() {
        MoneyUpperFunction fn = new MoneyUpperFunction();
        String result = (String) fn.apply(1234.56, null);
        assertEquals("壹仟贰佰叁拾肆元伍角陆分", result);
    }

    @Test
    @DisplayName("MoneyUpperFunction：整数金额带'整'")
    void moneyUpper_integerAmount() {
        MoneyUpperFunction fn = new MoneyUpperFunction();
        String result = (String) fn.apply(1000, null);
        assertEquals("壹仟元整", result);
    }

    @Test
    @DisplayName("MoneyUpperFunction：零元")
    void moneyUpper_zero() {
        MoneyUpperFunction fn = new MoneyUpperFunction();
        String result = (String) fn.apply(0, null);
        assertEquals("零元整", result);
    }

    @Test
    @DisplayName("MoneyUpperFunction：小写模式")
    void moneyUpper_lowerMode() {
        MoneyUpperFunction fn = new MoneyUpperFunction();
        String result = (String) fn.apply(1234.56, "lower");
        assertEquals("一仟二佰三拾四元五角六分", result);
    }

    @Test
    @DisplayName("MoneyUpperFunction：null 值返回 null")
    void moneyUpper_nullValue() {
        MoneyUpperFunction fn = new MoneyUpperFunction();
        assertNull(fn.apply(null, null));
    }

    @Test
    @DisplayName("MoneyUpperFunction：只有分没有角")
    void moneyUpper_fenOnly() {
        MoneyUpperFunction fn = new MoneyUpperFunction();
        String result = (String) fn.apply(0.05, null);
        assertEquals("零元伍分", result);
    }

    // ==================== DefaultFunction ====================

    @Test
    @DisplayName("DefaultFunction：null → 默认值")
    void defaultFunction_nullValue() {
        DefaultFunction fn = new DefaultFunction();
        assertEquals("N/A", fn.apply(null, "N/A"));
    }

    @Test
    @DisplayName("DefaultFunction：空字符串 → 默认值")
    void defaultFunction_emptyString() {
        DefaultFunction fn = new DefaultFunction();
        assertEquals("N/A", fn.apply("", "N/A"));
    }

    @Test
    @DisplayName("DefaultFunction：有值时原样返回")
    void defaultFunction_nonEmptyValue() {
        DefaultFunction fn = new DefaultFunction();
        assertEquals("hello", fn.apply("hello", "N/A"));
    }

    // ==================== RenderFunctionResolver ====================

    @Test
    @DisplayName("RenderFunctionResolver：解析管道语法")
    void resolver_parsePipeExpression() {
        RenderFunctionResolver resolver = new RenderFunctionResolver(
                providerFromList(List.of()));

        PipedExpression expr = resolver.resolve("date | format:'yyyy-MM-dd'");
        assertEquals("date", expr.fieldName());
        assertEquals(1, expr.functions().size());
        assertEquals("format", expr.functions().get(0).name());
        assertEquals("yyyy-MM-dd", expr.functions().get(0).arg());
    }

    @Test
    @DisplayName("RenderFunctionResolver：解析多函数管道")
    void resolver_parseMultipleFunctions() {
        RenderFunctionResolver resolver = new RenderFunctionResolver(
                providerFromList(List.of()));

        PipedExpression expr = resolver.resolve("amount | money | default:'零'");
        assertEquals("amount", expr.fieldName());
        assertEquals(2, expr.functions().size());
        assertEquals("money", expr.functions().get(0).name());
        assertEquals("default", expr.functions().get(1).name());
        assertEquals("零", expr.functions().get(1).arg());
    }

    @Test
    @DisplayName("RenderFunctionResolver：无函数时仅返回字段名")
    void resolver_noFunctions() {
        RenderFunctionResolver resolver = new RenderFunctionResolver(
                providerFromList(List.of()));

        PipedExpression expr = resolver.resolve("name");
        assertEquals("name", expr.fieldName());
        assertTrue(expr.functions().isEmpty());
    }

    @Test
    @DisplayName("RenderFunctionResolver：函数链式应用")
    void resolver_applyFunctionChain() {
        // 构建包含 DefaultFunction 和 DateFormatFunction 的解析器
        List<RenderFunction> functions = List.of(
                new DefaultFunction(),
                new DateFormatFunction()
        );
        RenderFunctionResolver resolver = new RenderFunctionResolver(
                providerFromList(functions));

        List<FunctionCall> calls = List.of(
                new FunctionCall("default", "2024-01-01"),
                new FunctionCall("format", "yyyy年MM月dd日")
        );

        // null → default → "2024-01-01" → format → "2024年01月01日"
        Object result = resolver.applyFunctions(null, calls);
        assertEquals("2024年01月01日", result);
    }
}
