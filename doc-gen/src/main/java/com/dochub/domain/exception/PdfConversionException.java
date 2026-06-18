package com.dochub.domain.exception;

/**
 * PDF 转换失败异常。
 * <p>
 * 当 Gotenberg 调用失败或转换超时时抛出。
 */
public class PdfConversionException extends DocHubException {

    private static final String ERROR_CODE = "PDF_CONVERSION_FAILED";

    public PdfConversionException(String message) {
        super(ERROR_CODE, message);
    }

    public PdfConversionException(String message, Throwable cause) {
        super(ERROR_CODE, message, cause);
    }
}
