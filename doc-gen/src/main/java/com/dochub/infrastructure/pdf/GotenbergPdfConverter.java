package com.dochub.infrastructure.pdf;

import com.dochub.domain.exception.PdfConversionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * 基于 Gotenberg 的 PDF 转换器。
 * <p>
 * 通过 HTTP 调用 Gotenberg /forms/libreoffice/convert 端点将 docx/xlsx 转 PDF。
 * 支持失败自动重试（首次失败后重试一次）。
 */
public class GotenbergPdfConverter {

    private static final Logger log = LoggerFactory.getLogger(GotenbergPdfConverter.class);

    private final GotenbergProperties properties;
    private final RestClient restClient;

    public GotenbergPdfConverter(GotenbergProperties properties) {
        this(properties, RestClient.builder()
                .baseUrl(properties.getEndpoint())
                .requestFactory(createRequestFactory(properties.getTimeout()))
                .build());
    }

    /**
     * 支持注入自定义 RestClient 的构造器，便于测试。
     */
    GotenbergPdfConverter(GotenbergProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    /**
     * 将文档转换为 PDF。
     *
     * @param documentData 文档字节数据
     * @param fileName     文件名（含扩展名）
     * @param sourceFormat 源格式（如 docx、xlsx）
     * @return PDF 字节流
     * @throws PdfConversionException 转换失败时抛出
     */
    public byte[] convertToPdf(byte[] documentData, String fileName, String sourceFormat) {
        if (properties.isRetryEnabled()) {
            return convertWithRetry(documentData, fileName, sourceFormat);
        }
        return doConvert(documentData, fileName, sourceFormat);
    }

    /**
     * 带重试的转换逻辑：首次失败后自动重试一次。
     */
    private byte[] convertWithRetry(byte[] documentData, String fileName, String sourceFormat) {
        try {
            return doConvert(documentData, fileName, sourceFormat);
        } catch (PdfConversionException firstFailure) {
            log.warn("PDF 转换首次失败，准备重试 [fileName={}, sourceFormat={}]",
                    fileName, sourceFormat, firstFailure);
            try {
                return doConvert(documentData, fileName, sourceFormat);
            } catch (PdfConversionException retryFailure) {
                throw new PdfConversionException(
                        String.format("PDF 转换重试仍失败 [fileName=%s, sourceFormat=%s]", fileName, sourceFormat),
                        retryFailure);
            }
        }
    }

    /**
     * 执行单次转换请求。
     */
    byte[] doConvert(byte[] documentData, String fileName, String sourceFormat) {
        try {
            // 构造 multipart 请求体
            MultiValueMap<String, Object> formData = new LinkedMultiValueMap<>();
            formData.add("files", new ByteArrayResource(documentData) {
                @Override
                public String getFilename() {
                    return fileName;
                }
            });

            log.info("开始 PDF 转换 [fileName={}, sourceFormat={}]", fileName, sourceFormat);

            byte[] result = restClient.post()
                    .uri("/forms/libreoffice/convert")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(formData)
                    .retrieve()
                    .body(byte[].class);

            if (result == null || result.length == 0) {
                throw new PdfConversionException(
                        String.format("Gotenberg 返回空响应 [fileName=%s, sourceFormat=%s]", fileName, sourceFormat));
            }

            log.info("PDF 转换完成 [fileName={}, size={}bytes]", fileName, result.length);
            return result;
        } catch (PdfConversionException e) {
            throw e;
        } catch (Exception e) {
            throw new PdfConversionException(
                    String.format("调用 Gotenberg 转换失败 [fileName=%s, sourceFormat=%s]", fileName, sourceFormat),
                    e);
        }
    }

    /**
     * 创建带超时设置的请求工厂。
     */
    private static ClientHttpRequestFactory createRequestFactory(Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = (int) timeout.toMillis();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        return factory;
    }
}
