package com.dochub.application.scenario;

import com.dochub.domain.template.DataTransformer;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 合同场景数据转换器。
 * 将合同业务参数映射为模板渲染数据。
 */
@Component
public class ContractDataTransformer implements DataTransformer {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy年MM月dd日");

    @Override
    public String getCategoryCode() {
        return "contract";
    }

    @Override
    public Map<String, Object> transform(Map<String, Object> businessData) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 甲方
        result.put("party_a", businessData.getOrDefault("party_a", ""));
        // 乙方
        result.put("party_b", businessData.getOrDefault("party_b", ""));
        // 金额
        Object amount = businessData.get("amount");
        result.put("amount", amount != null ? amount : 0);
        // 金额大写（使用管道函数）
        result.put("amount_upper", amount != null ? amount : 0);
        // 签约日期
        String signDate = (String) businessData.getOrDefault("sign_date",
                LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE));
        result.put("sign_date", signDate);
        result.put("sign_date_formatted", formatDate(signDate));
        // 合同标的
        result.put("contract_subject", businessData.getOrDefault("contract_subject", ""));

        return result;
    }

    private String formatDate(String isoDate) {
        try {
            LocalDate date = LocalDate.parse(isoDate);
            return date.format(DATE_FORMATTER);
        } catch (Exception e) {
            return isoDate;
        }
    }
}
