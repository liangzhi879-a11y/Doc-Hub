package com.dochub.infrastructure.engine.excel;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.alibaba.excel.write.metadata.fill.FillConfig;
import com.dochub.domain.exception.RenderException;
import com.dochub.domain.template.JsonSchemaResult;
import com.dochub.domain.template.PlaceholderInfo;
import com.dochub.domain.template.TemplateEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

/**
 * Excel 模板引擎 —— 基于 EasyExcel 的 TemplateEngine SPI 实现。
 * <p>
 * 使用 EasyExcel 的模板填充模式（withTemplate + fill）渲染 Excel 文件。
 * 支持单值填充和列表动态行扩展。
 */
@Component
public class ExcelTemplateEngine implements TemplateEngine {

    private static final Logger log = LoggerFactory.getLogger(ExcelTemplateEngine.class);

    /** 列表填充配置：forceNewRow = true 实现动态行扩展 */
    private static final FillConfig FILL_CONFIG = FillConfig.builder().forceNewRow(true).build();

    private final ExcelPlaceholderExtractor placeholderExtractor = new ExcelPlaceholderExtractor();
    private final ExcelSchemaGenerator schemaGenerator = new ExcelSchemaGenerator();

    @Override
    public boolean supports(String type) {
        return "excel".equals(type);
    }

    @Override
    public JsonSchemaResult extractSchema(byte[] templateData) {
        List<PlaceholderInfo> placeholders = placeholderExtractor.extract(templateData);
        String schemaJson = schemaGenerator.generate(placeholders);
        return new JsonSchemaResult(schemaJson, placeholders);
    }

    @Override
    public byte[] render(byte[] templateData, Map<String, Object> data) {
        try (ByteArrayInputStream templateStream = new ByteArrayInputStream(templateData);
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            ExcelWriter excelWriter = EasyExcel.write(outputStream)
                    .withTemplate(templateStream)
                    .build();

            try {
                // 获取 Sheet 数量
                int sheetCount = excelWriter.writeContext().writeWorkbookHolder().getWorkbook().getNumberOfSheets();

                for (int i = 0; i < sheetCount; i++) {
                    WriteSheet writeSheet = EasyExcel.writerSheet(i).build();

                    // 分离列表数据和单值数据
                    Map<String, Object> singleData = new java.util.HashMap<>();
                    for (Map.Entry<String, Object> entry : data.entrySet()) {
                        if (entry.getValue() instanceof List) {
                            // 列表数据：使用 FillConfig（forceNewRow=true）填充
                            @SuppressWarnings("unchecked")
                            List<Map<String, Object>> listData = (List<Map<String, Object>>) entry.getValue();
                            for (Map<String, Object> item : listData) {
                                // 列表项需要包装在以列表名为 key 的 Map 中
                                Map<String, Object> wrappedItem = Map.of(entry.getKey(), item);
                                excelWriter.fill(wrappedItem, FILL_CONFIG, writeSheet);
                            }
                        } else {
                            singleData.put(entry.getKey(), entry.getValue());
                        }
                    }

                    // 单值数据填充
                    if (!singleData.isEmpty()) {
                        excelWriter.fill(singleData, writeSheet);
                    }
                }
            } finally {
                excelWriter.finish();
            }

            return outputStream.toByteArray();
        } catch (RenderException e) {
            throw e;
        } catch (Exception e) {
            throw new RenderException("Excel 模板渲染失败", e);
        }
    }
}
