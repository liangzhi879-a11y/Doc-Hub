package com.dochub.application;

import com.dochub.domain.exception.RenderException;
import com.dochub.domain.template.RenderRequest;
import com.dochub.domain.template.RenderResult;
import com.dochub.domain.template.TemplateDescriptor;
import com.dochub.domain.template.TemplateEngine;
import com.dochub.domain.template.TemplateEngineRegistry;
import com.dochub.infrastructure.observability.DocumentGenerationMetrics;
import com.dochub.infrastructure.pdf.GotenbergPdfConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;

/**
 * 文档生成编排服务。
 * <p>
 * 协调模板引擎选择、数据校验、文档渲染、PDF 转换等步骤，
 * 提供端到端的文档生成能力。
 */
@Component
public class DocumentGenerationService {

    private static final Logger log = LoggerFactory.getLogger(DocumentGenerationService.class);

    private static final DateTimeFormatter FILENAME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final TemplateEngineRegistry registry;
    private final SchemaValidator schemaValidator;
    private final GotenbergPdfConverter pdfConverter;
    private final DocumentGenerationMetrics metrics;

    public DocumentGenerationService(TemplateEngineRegistry registry,
                                     SchemaValidator schemaValidator,
                                     Optional<GotenbergPdfConverter> pdfConverter,
                                     DocumentGenerationMetrics metrics) {
        this.registry = registry;
        this.schemaValidator = schemaValidator;
        this.pdfConverter = pdfConverter.orElse(null);
        this.metrics = metrics;
    }

    /**
     * 执行文档生成流程。
     * <p>
     * 编排步骤：
     * 1. 根据模板类型选择引擎
     * 2. 校验数据（如果有 Schema）
     * 3. 渲染文档
     * 4. 如果需要 PDF，调用转换器
     * 5. 返回结果
     *
     * @param request 渲染请求
     * @return 渲染结果
     */
    public RenderResult generate(RenderRequest request) {
        long startTime = System.nanoTime();
        String templateType = request.getTemplateDescriptor().getType();
        String outputFormat = request.getOutputFormat();

        try {
            // 1. 根据模板类型选择引擎
            TemplateEngine engine = registry.getEngine(templateType);
            log.debug("选择模板引擎: {}，模板类型: {}", engine.getClass().getSimpleName(), templateType);

            // 2. 校验数据（如果有 Schema）
            String schemaJson = request.getTemplateDescriptor().getSchemaJson();
            if (schemaJson != null && !schemaJson.isBlank()) {
                schemaValidator.validate(schemaJson, request.getData());
                log.debug("数据校验通过");
            }

            // 3. 渲染文档
            byte[] renderedData = engine.render(request.getTemplateData(), request.getData());
            log.debug("文档渲染完成，输出大小: {} bytes", renderedData.length);

            // 4. 如果需要 PDF，调用转换器（未配置 Gotenberg 时跳过）
            if ("pdf".equals(outputFormat)) {
                if (pdfConverter == null) {
                    throw new RenderException("PDF 转换未启用：Gotenberg 服务未配置");
                }
                String sourceFormat = getSourceFormat(templateType);
                renderedData = pdfConverter.convertToPdf(renderedData, "document." + sourceFormat, sourceFormat);
                log.debug("PDF 转换完成，输出大小: {} bytes", renderedData.length);
            }

            // 5. 返回结果（本期先返回字节，S2 再存储）
            String fileName = generateFileName(request);
            RenderResult result = new RenderResult(renderedData, outputFormat, fileName);

            // 记录生成耗时
            metrics.recordGenerateDuration(templateType, outputFormat,
                    Duration.ofNanos(System.nanoTime() - startTime));

            return result;
        } catch (Exception e) {
            // 记录生成错误
            metrics.recordGenerateError(templateType, e.getClass().getSimpleName());
            throw e;
        }
    }

    /**
     * 根据模板类型获取源文件扩展名。
     */
    private String getSourceFormat(String templateType) {
        return switch (templateType) {
            case "word" -> "docx";
            case "excel" -> "xlsx";
            default -> throw new RenderException("不支持的模板类型: " + templateType);
        };
    }

    /**
     * 根据模板名和时间戳生成文件名。
     */
    private String generateFileName(RenderRequest request) {
        String templateName = request.getTemplateDescriptor().getName();
        // 清理模板名中的特殊字符
        String safeName = templateName.replaceAll("[^a-zA-Z0-9\\u4e00-\\u9fa5_-]", "_");
        String timestamp = LocalDateTime.now().format(FILENAME_FORMATTER);
        String extension = getExtension(request.getOutputFormat(), request.getTemplateDescriptor().getType());
        return safeName + "_" + timestamp + "." + extension;
    }

    /**
     * 根据输出格式和模板类型获取文件扩展名。
     */
    private String getExtension(String outputFormat, String templateType) {
        if ("pdf".equals(outputFormat)) {
            return "pdf";
        }
        return getSourceFormat(templateType);
    }
}
