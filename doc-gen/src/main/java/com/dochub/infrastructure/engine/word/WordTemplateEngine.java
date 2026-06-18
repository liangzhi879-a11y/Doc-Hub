package com.dochub.infrastructure.engine.word;

import com.deepoove.poi.XWPFTemplate;
import com.deepoove.poi.config.Configure;
import com.deepoove.poi.config.ConfigureBuilder;
import com.deepoove.poi.data.Pictures;
import com.dochub.domain.exception.RenderException;
import com.dochub.domain.template.JsonSchemaResult;
import com.dochub.domain.template.PlaceholderInfo;
import com.dochub.domain.template.RenderFunction;
import com.dochub.domain.template.TemplateEngine;
import com.dochub.infrastructure.engine.function.RenderFunctionResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Word 模板引擎 —— 基于 poi-tl 的 TemplateEngine SPI 实现。
 * <p>
 * 使用 poi-tl 的 XWPFTemplate 编译模板并渲染数据。
 * 支持文本占位符、动态表格行循环、图片（Base64/URL）、管道函数。
 */
@Component
public class WordTemplateEngine implements TemplateEngine {

    private static final Logger log = LoggerFactory.getLogger(WordTemplateEngine.class);

    private final WordPlaceholderExtractor placeholderExtractor = new WordPlaceholderExtractor();
    private final WordSchemaGenerator schemaGenerator = new WordSchemaGenerator();
    private final ObjectProvider<RenderFunction> functionProvider;
    private final RenderFunctionResolver functionResolver;

    public WordTemplateEngine(ObjectProvider<RenderFunction> functionProvider,
                              RenderFunctionResolver functionResolver) {
        this.functionProvider = functionProvider;
        this.functionResolver = functionResolver;
    }

    @Override
    public boolean supports(String type) {
        return "word".equals(type);
    }

    @Override
    public JsonSchemaResult extractSchema(byte[] templateData) {
        List<PlaceholderInfo> placeholders = placeholderExtractor.extract(templateData);
        String schemaJson = schemaGenerator.generate(placeholders);
        return new JsonSchemaResult(schemaJson, placeholders);
    }

    @Override
    public byte[] render(byte[] templateData, Map<String, Object> data) {
        try {
            // 1. 预处理数据：处理图片和管道函数
            Map<String, Object> processedData = preprocessData(data);

            // 2. 配置 poi-tl（可选：注册自定义插件）
            Configure config = Configure.builder().build();

            // 3. 编译模板并渲染
            try (ByteArrayInputStream templateStream = new ByteArrayInputStream(templateData);
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

                XWPFTemplate template = XWPFTemplate.compile(templateStream, config);
                template.render(processedData);
                template.write(outputStream);

                log.debug("Word 模板渲染完成，输出大小 {} bytes", outputStream.size());
                return outputStream.toByteArray();
            }

        } catch (RenderException e) {
            throw e;
        } catch (Exception e) {
            throw new RenderException("Word 模板渲染失败: " + e.getMessage(), e);
        }
    }

    /**
     * 预处理数据：处理图片字段和管道函数。
     */
    private Map<String, Object> preprocessData(Map<String, Object> data) {
        Map<String, Object> result = new HashMap<>();

        for (Map.Entry<String, Object> entry : data.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            // 处理图片字段
            if (isImageField(key, value)) {
                result.put(key, convertToPictureData(value));
            }
            // 处理管道函数（如果 key 含管道语法）
            else if (key.contains("|")) {
                RenderFunctionResolver.PipedExpression expr = functionResolver.resolve(key);
                Object processed = functionResolver.applyFunctions(value, expr.functions());
                result.put(expr.fieldName(), processed);
            }
            // 处理列表数据（动态表格）
            else if (value instanceof List) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> list = (List<Map<String, Object>>) value;
                // poi-tl 使用 {{#items}} 行循环语法，列表数据直接传递
                result.put(key, list);
            }
            // 普通字段
            else {
                result.put(key, value);
            }
        }

        return result;
    }

    /**
     * 判断是否为图片字段。
     */
    private boolean isImageField(String key, Object value) {
        String lowerKey = key.toLowerCase();
        // 命名约定：image/logo/photo/picture/sign
        boolean isImageKey = lowerKey.contains("image") || lowerKey.contains("logo")
                || lowerKey.contains("photo") || lowerKey.contains("picture")
                || lowerKey.contains("sign");

        // 值为 Map 且含 url/base64/image 键
        boolean isImageData = value instanceof Map;
        if (isImageData) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) value;
            isImageData = map.containsKey("url") || map.containsKey("base64")
                    || map.containsKey("image") || map.containsKey("path");
        }

        return isImageKey || isImageData;
    }

    /**
     * 将图片数据转换为 poi-tl 的 PictureRenderData。
     */
    private Object convertToPictureData(Object value) {
        if (value instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) value;

            // URL 图片
            if (map.containsKey("url")) {
                String url = (String) map.get("url");
                int width = map.containsKey("width") ? ((Number) map.get("width")).intValue() : 100;
                int height = map.containsKey("height") ? ((Number) map.get("height")).intValue() : 100;
                return Pictures.ofUrl(url).size(width, height).create();
            }

            // Base64 图片
            if (map.containsKey("base64")) {
                String base64 = (String) map.get("base64");
                int width = map.containsKey("width") ? ((Number) map.get("width")).intValue() : 100;
                int height = map.containsKey("height") ? ((Number) map.get("height")).intValue() : 100;
                // poi-tl 的 Pictures.ofBase64 需要图片类型参数
                return Pictures.ofBase64(base64, com.deepoove.poi.data.PictureType.PNG)
                        .size(width, height).create();
            }

            // 本地路径图片
            if (map.containsKey("path")) {
                String path = (String) map.get("path");
                int width = map.containsKey("width") ? ((Number) map.get("width")).intValue() : 100;
                int height = map.containsKey("height") ? ((Number) map.get("height")).intValue() : 100;
                return Pictures.ofLocal(path).size(width, height).create();
            }
        }

        // 字符串值：尝试作为 URL 或 Base64
        if (value instanceof String) {
            String str = (String) value;
            // 如果是 Base64 格式（以 data:image 开头或纯 Base64）
            if (str.startsWith("data:image") || str.length() > 200 && !str.startsWith("http")) {
                // 去掉 data:image/png;base64, 前缀
                String base64 = str.startsWith("data:image") ? str.substring(str.indexOf(",") + 1) : str;
                return Pictures.ofBase64(base64, com.deepoove.poi.data.PictureType.PNG)
                        .size(100, 100).create();
            }
            // URL
            if (str.startsWith("http://") || str.startsWith("https://")) {
                return Pictures.ofUrl(str).size(100, 100).create();
            }
        }

        // 无法处理，返回原值
        return value;
    }
}