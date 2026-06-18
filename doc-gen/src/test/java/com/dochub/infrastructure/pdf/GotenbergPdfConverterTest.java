package com.dochub.infrastructure.pdf;

import com.dochub.domain.exception.PdfConversionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * GotenbergPdfConverter 单元测试。
 * <p>
 * 通过 spy 模拟 doConvert 方法，验证重试逻辑和异常抛出。
 * 实际 HTTP 调用在集成测试中处理。
 */
class GotenbergPdfConverterTest {

    private GotenbergProperties properties;
    private RestClient mockRestClient;

    @BeforeEach
    void setUp() {
        properties = new GotenbergProperties();
        properties.setEndpoint("http://localhost:3000");
        properties.setTimeout(Duration.ofSeconds(30));
        mockRestClient = mock(RestClient.class);
    }

    @Test
    void shouldReturnPdfWhenRetryEnabledAndFirstCallSucceeds() {
        properties.setRetryEnabled(true);
        GotenbergPdfConverter converter = spy(new GotenbergPdfConverter(properties, mockRestClient));
        byte[] expectedPdf = new byte[]{1, 2, 3, 4};

        // 首次调用 doConvert 即成功
        doReturn(expectedPdf).when(converter).doConvert(any(), anyString(), anyString());

        byte[] result = converter.convertToPdf(new byte[]{5, 6}, "test.docx", "docx");

        assertThat(result).isEqualTo(expectedPdf);
        verify(converter, times(1)).doConvert(any(), anyString(), anyString());
    }

    @Test
    void shouldSucceedOnRetryWhenFirstCallFails() {
        properties.setRetryEnabled(true);
        GotenbergPdfConverter converter = spy(new GotenbergPdfConverter(properties, mockRestClient));
        byte[] expectedPdf = new byte[]{1, 2, 3, 4};

        // 首次 doConvert 失败，重试成功
        doThrow(new PdfConversionException("首次调用失败"))
                .doReturn(expectedPdf)
                .when(converter).doConvert(any(), anyString(), anyString());

        byte[] result = converter.convertToPdf(new byte[]{5, 6}, "test.docx", "docx");

        assertThat(result).isEqualTo(expectedPdf);
        // 验证 doConvert 被调用了两次（首次 + 重试）
        verify(converter, times(2)).doConvert(any(), anyString(), anyString());
    }

    @Test
    void shouldThrowPdfConversionExceptionWhenRetryStillFails() {
        properties.setRetryEnabled(true);
        GotenbergPdfConverter converter = spy(new GotenbergPdfConverter(properties, mockRestClient));

        // 两次 doConvert 都失败
        doThrow(new PdfConversionException("调用失败"))
                .when(converter).doConvert(any(), anyString(), anyString());

        assertThatThrownBy(() -> converter.convertToPdf(new byte[]{5, 6}, "test.docx", "docx"))
                .isInstanceOf(PdfConversionException.class)
                .hasMessageContaining("PDF 转换重试仍失败");

        // 验证 doConvert 被调用了两次（首次 + 重试）
        verify(converter, times(2)).doConvert(any(), anyString(), anyString());
    }

    @Test
    void shouldThrowDirectlyWhenRetryDisabledAndCallFails() {
        properties.setRetryEnabled(false);
        GotenbergPdfConverter converter = spy(new GotenbergPdfConverter(properties, mockRestClient));

        doThrow(new PdfConversionException("调用失败"))
                .when(converter).doConvert(any(), anyString(), anyString());

        assertThatThrownBy(() -> converter.convertToPdf(new byte[]{5, 6}, "test.docx", "docx"))
                .isInstanceOf(PdfConversionException.class)
                .hasMessage("调用失败");

        // 重试禁用时只调用一次 doConvert
        verify(converter, times(1)).doConvert(any(), anyString(), anyString());
    }

    @Test
    void shouldSucceedWhenRetryDisabledAndCallSucceeds() {
        properties.setRetryEnabled(false);
        GotenbergPdfConverter converter = spy(new GotenbergPdfConverter(properties, mockRestClient));
        byte[] expectedPdf = new byte[]{10, 20, 30};

        doReturn(expectedPdf).when(converter).doConvert(any(), anyString(), anyString());

        byte[] result = converter.convertToPdf(new byte[]{5, 6}, "test.xlsx", "xlsx");

        assertThat(result).isEqualTo(expectedPdf);
        verify(converter, times(1)).doConvert(any(), anyString(), anyString());
    }

    @Test
    void shouldPropagateRuntimeExceptionWhenDoConvertThrowsNonPdfException() {
        properties.setRetryEnabled(false);
        GotenbergPdfConverter converter = spy(new GotenbergPdfConverter(properties, mockRestClient));

        // 模拟 doConvert 抛出非 PdfConversionException 的异常
        // 注意：实际 doConvert 内部会包装为 PdfConversionException，此处验证 convertToPdf 的传播行为
        doThrow(new RuntimeException("网络连接超时"))
                .when(converter).doConvert(any(), anyString(), anyString());

        assertThatThrownBy(() -> converter.convertToPdf(new byte[]{5}, "test.docx", "docx"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("网络连接超时");
    }

    @Test
    void shouldRetryOnNonPdfExceptionAndWrapInPdfConversionException() {
        properties.setRetryEnabled(true);
        GotenbergPdfConverter converter = spy(new GotenbergPdfConverter(properties, mockRestClient));

        // 首次抛出 RuntimeException（被 doConvert 包装为 PdfConversionException），重试也失败
        doThrow(new PdfConversionException("调用 Gotenberg 转换失败", new RuntimeException("网络错误")))
                .when(converter).doConvert(any(), anyString(), anyString());

        assertThatThrownBy(() -> converter.convertToPdf(new byte[]{5}, "test.docx", "docx"))
                .isInstanceOf(PdfConversionException.class)
                .hasMessageContaining("PDF 转换重试仍失败");

        verify(converter, times(2)).doConvert(any(), anyString(), anyString());
    }
}
