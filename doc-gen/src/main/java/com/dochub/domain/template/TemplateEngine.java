package com.dochub.domain.template;

import java.util.Map;

/**
 * 模板引擎 SPI 核心接口。
 * 新增文档格式仅需实现此接口并注册为 Spring Bean，核心代码零改动。
 */
public interface TemplateEngine {

    /**
     * 是否支持指定模板类型。
     *
     * @param type 模板类型，如 "word"、"excel"
     * @return 是否支持
     */
    boolean supports(String type);

    /**
     * 从模板文件中提取占位符并生成 JSON Schema。
     *
     * @param templateData 模板文件字节数据
     * @return Schema 提取结果
     */
    JsonSchemaResult extractSchema(byte[] templateData);

    /**
     * 使用数据渲染模板，返回生成文件字节。
     *
     * @param templateData 模板文件字节数据
     * @param data         渲染数据
     * @return 生成文件字节数据
     */
    byte[] render(byte[] templateData, Map<String, Object> data);
}
