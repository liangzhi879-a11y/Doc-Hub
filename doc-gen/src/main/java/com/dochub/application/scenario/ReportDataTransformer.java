package com.dochub.application.scenario;

import com.dochub.domain.template.DataTransformer;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 报表场景数据转换器。
 * 将报表业务参数映射为模板渲染数据。
 */
@Component
public class ReportDataTransformer implements DataTransformer {

    @Override
    public String getCategoryCode() {
        return "report";
    }

    @Override
    public Map<String, Object> transform(Map<String, Object> businessData) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 报表标题
        result.put("title", businessData.getOrDefault("title", ""));
        // 报告期
        result.put("period", businessData.getOrDefault("period", ""));
        // 部门
        result.put("department", businessData.getOrDefault("department", ""));
        // 生成日期
        result.put("generated_date", java.time.LocalDate.now().toString());

        return result;
    }
}
