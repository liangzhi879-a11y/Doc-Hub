package com.dochub.domain.template;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 场景化数据转换 SPI。
 * 将业务参数（如合同参数）映射为模板渲染数据。
 */
public interface DataTransformer {

    /**
     * 对应的模板类别编码，与 TemplateCategory.code 一致。
     */
    String getCategoryCode();

    /**
     * 将业务数据转换为模板渲染所需的数据格式。
     *
     * @param businessData 业务层传入的原始参数
     * @return 模板渲染所需的数据
     */
    Map<String, Object> transform(Map<String, Object> businessData);
}
