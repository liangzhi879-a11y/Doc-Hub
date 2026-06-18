package com.dochub.infrastructure.engine.function;

import org.springframework.stereotype.Component;

import com.dochub.domain.template.RenderFunction;

/**
 * 默认值渲染函数。
 * 管道语法：{{field | default:'N/A'}}
 * 当字段值为 null 或空字符串时，返回 arg 作为默认值。
 */
@Component
public class DefaultFunction implements RenderFunction {

    @Override
    public String getName() {
        return "default";
    }

    @Override
    public Object apply(Object value, String arg) {
        if (value == null) {
            return arg;
        }
        if (value instanceof String str && str.isEmpty()) {
            return arg;
        }
        return value;
    }
}
