package com.dochub.infrastructure.engine.function;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.dochub.domain.template.RenderFunction;

/**
 * 渲染函数解析器。
 * 解析管道语法并依次应用函数链。
 * <p>
 * 示例：输入 "date | format:'yyyy-MM-dd'"
 * 输出：{ fieldName: "date", functions: [{name:"format", arg:"yyyy-MM-dd"}] }
 */
@Component
public class RenderFunctionResolver {

    private final ObjectProvider<RenderFunction> functionProvider;

    public RenderFunctionResolver(ObjectProvider<RenderFunction> functionProvider) {
        this.functionProvider = functionProvider;
    }

    /**
     * 解析管道表达式。
     *
     * @param expression 管道表达式，如 "date | format:'yyyy-MM-dd'"
     * @return 解析结果
     */
    public PipedExpression resolve(String expression) {
        Objects.requireNonNull(expression, "表达式不能为 null");

        String[] segments = expression.split("\\|");
        String fieldName = segments[0].trim();
        List<FunctionCall> functions = new ArrayList<>();

        for (int i = 1; i < segments.length; i++) {
            String segment = segments[i].trim();
            functions.add(parseFunctionCall(segment));
        }

        return new PipedExpression(fieldName, functions);
    }

    /**
     * 依次应用函数链。
     *
     * @param value  原始值
     * @param calls  函数调用列表
     * @return 经过函数链处理后的值
     */
    public Object applyFunctions(Object value, List<FunctionCall> calls) {
        Object result = value;
        for (FunctionCall call : calls) {
            RenderFunction fn = findFunction(call.name());
            if (fn != null) {
                result = fn.apply(result, call.arg());
            }
        }
        return result;
    }

    /**
     * 按名称查找注册的渲染函数。
     */
    private RenderFunction findFunction(String name) {
        for (RenderFunction fn : functionProvider) {
            if (fn.getName().equals(name)) {
                return fn;
            }
        }
        return null;
    }

    /**
     * 解析单个函数调用段，如 "format:'yyyy-MM-dd'"。
     */
    private FunctionCall parseFunctionCall(String segment) {
        int colonIndex = segment.indexOf(':');
        if (colonIndex < 0) {
            return new FunctionCall(segment.trim(), null);
        }
        String name = segment.substring(0, colonIndex).trim();
        String arg = segment.substring(colonIndex + 1).trim();
        // 去掉引号
        if ((arg.startsWith("'") && arg.endsWith("'")) ||
                (arg.startsWith("\"") && arg.endsWith("\""))) {
            arg = arg.substring(1, arg.length() - 1);
        }
        return new FunctionCall(name, arg);
    }

    /**
     * 管道表达式解析结果。
     */
    public record PipedExpression(String fieldName, List<FunctionCall> functions) {
    }

    /**
     * 函数调用信息。
     */
    public record FunctionCall(String name, String arg) {
    }
}
