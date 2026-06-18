package com.dochub.domain.template;

/**
 * 自定义渲染函数 SPI。
 * 管道语法 {{field | fnName:'arg'}} 中 fnName 对应的函数实现。
 */
public interface RenderFunction {

    /**
     * 函数名，如 "format"、"money"。
     */
    String getName();

    /**
     * 应用函数。
     *
     * @param value 模板字段的原始值
     * @param arg   管道语法中冒号后的参数，可为 null
     * @return 转换后的值
     */
    Object apply(Object value, String arg);
}
