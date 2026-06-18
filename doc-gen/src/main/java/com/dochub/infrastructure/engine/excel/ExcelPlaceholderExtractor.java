package com.dochub.infrastructure.engine.excel;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.metadata.data.ReadCellData;
import com.dochub.domain.template.PlaceholderInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Excel 占位符提取器。
 * <p>
 * 使用 EasyExcel 读取模板所有 Sheet 的所有单元格，
 * 通过正则匹配 {.field} 和 {list.field} 格式的占位符。
 */
public class ExcelPlaceholderExtractor {

    private static final Logger log = LoggerFactory.getLogger(ExcelPlaceholderExtractor.class);

    /** 单值占位符正则：{.field} */
    private static final Pattern SINGLE_PATTERN = Pattern.compile("\\{\\.(\\w+)}");

    /** 列表占位符正则：{list.field} */
    private static final Pattern LIST_PATTERN = Pattern.compile("\\{(\\w+)\\.(\\w+)}");

    /**
     * 从 Excel 模板字节数据中提取所有占位符。
     *
     * @param templateData 模板文件字节数据
     * @return 去重后的占位符信息列表
     */
    public List<PlaceholderInfo> extract(byte[] templateData) {
        // 使用 key 去重：name -> PlaceholderInfo
        Map<String, PlaceholderInfo> placeholderMap = new LinkedHashMap<>();

        try {
            // 获取 Sheet 数量
            ByteArrayInputStream inputStream = new ByteArrayInputStream(templateData);
            // 使用同步方式读取所有 Sheet
            int sheetCount = EasyExcel.read(inputStream).build().excelExecutor().sheetList().size();

            for (int sheetIndex = 0; sheetIndex < sheetCount; sheetIndex++) {
                inputStream.reset();
                extractFromSheet(templateData, sheetIndex, placeholderMap);
            }
        } catch (Exception e) {
            log.warn("提取 Excel 占位符时发生异常", e);
        }

        return new ArrayList<>(placeholderMap.values());
    }

    /**
     * 从指定 Sheet 提取占位符。
     */
    private void extractFromSheet(byte[] templateData, int sheetIndex,
                                  Map<String, PlaceholderInfo> placeholderMap) {
        ByteArrayInputStream inputStream = new ByteArrayInputStream(templateData);

        EasyExcel.read(inputStream, new AnalysisEventListener<Map<Integer, String>>() {
            private int currentRowNum = 0;

            @Override
            public void invoke(Map<Integer, String> row, AnalysisContext context) {
                currentRowNum++;
                if (row == null) {
                    return;
                }
                for (Map.Entry<Integer, String> entry : row.entrySet()) {
                    String cellValue = entry.getValue();
                    if (cellValue == null || cellValue.isEmpty()) {
                        continue;
                    }
                    int colIndex = entry.getKey() != null ? entry.getKey() : 0;
                    String path = "Sheet" + (sheetIndex + 1) + "第" + currentRowNum + "行第" + (colIndex + 1) + "列";
                    parsePlaceholders(cellValue, path, placeholderMap);
                }
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
                // 读取完成
            }
        }).sheet(sheetIndex).doRead();
    }

    /**
     * 解析单元格文本中的占位符。
     */
    void parsePlaceholders(String cellValue, String path, Map<String, PlaceholderInfo> placeholderMap) {
        // 先匹配列表占位符 {list.field}
        Matcher listMatcher = LIST_PATTERN.matcher(cellValue);
        while (listMatcher.find()) {
            String listName = listMatcher.group(1);
            String fieldName = listMatcher.group(2);
            String key = listName + "." + fieldName;
            if (!placeholderMap.containsKey(key)) {
                String type = inferType(fieldName, true);
                placeholderMap.put(key, new PlaceholderInfo(key, type, path));
            }
        }

        // 再匹配单值占位符 {.field}
        Matcher singleMatcher = SINGLE_PATTERN.matcher(cellValue);
        while (singleMatcher.find()) {
            String fieldName = singleMatcher.group(1);
            if (!placeholderMap.containsKey(fieldName)) {
                String type = inferType(fieldName, false);
                placeholderMap.put(fieldName, new PlaceholderInfo(fieldName, type, path));
            }
        }
    }

    /**
     * 根据命名约定推测占位符类型。
     * <ul>
     *   <li>count/amount → number</li>
     *   <li>list 前缀 → array</li>
     *   <li>其余 → string</li>
     * </ul>
     */
    String inferType(String fieldName, boolean isList) {
        if (isList) {
            // 列表占位符中的字段：如果字段名含 count/amount 则为 number，否则为 string
            // 列表占位符本身标记为 array
            return "array";
        }
        String lower = fieldName.toLowerCase();
        if (lower.contains("count") || lower.contains("amount") || lower.contains("qty")
                || lower.contains("price") || lower.contains("total") || lower.contains("num")) {
            return "number";
        }
        return "string";
    }
}
