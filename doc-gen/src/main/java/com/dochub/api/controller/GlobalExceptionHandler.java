package com.dochub.api.controller;

import com.dochub.api.dto.ApiResponse;
import com.dochub.domain.exception.DocHubException;
import com.dochub.domain.exception.PdfConversionException;
import com.dochub.domain.exception.RenderException;
import com.dochub.domain.exception.SchemaValidationException;
import com.dochub.domain.exception.StorageException;
import com.dochub.domain.exception.TemplateEngineNotFoundException;
import com.dochub.domain.exception.TemplateNotFoundException;
import com.dochub.infrastructure.security.SecurityViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * 全局异常处理器。
 * 将领域异常转为统一响应格式，包含字段级错误信息。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理 Schema 校验异常 → 400，返回字段级错误列表。
     */
    @ExceptionHandler(SchemaValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleSchemaValidation(SchemaValidationException ex) {
        log.warn("数据校验失败: {}", ex.getMessage());
        List<ApiResponse.FieldErrorDto> fieldErrors = ex.getFieldErrors().stream()
                .map(fe -> new ApiResponse.FieldErrorDto(fe.getField(), fe.getMessage(), fe.getRejectedValue()))
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, ex.getMessage(), fieldErrors));
    }

    /**
     * 处理模板未找到异常 → 404。
     */
    @ExceptionHandler(TemplateNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleTemplateNotFound(TemplateNotFoundException ex) {
        log.warn("模板未找到: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(404, ex.getMessage()));
    }

    /**
     * 处理存储异常（文件不存在等）→ 404 或 500。
     */
    @ExceptionHandler(StorageException.class)
    public ResponseEntity<ApiResponse<Void>> handleStorageException(StorageException ex) {
        if (ex.getMessage() != null && ex.getMessage().contains("不存在")) {
            log.warn("文件不存在: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, ex.getMessage()));
        }
        log.error("存储异常: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(500, ex.getMessage()));
    }

    /**
     * 处理模板引擎未找到异常 → 400。
     */
    @ExceptionHandler(TemplateEngineNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleTemplateEngineNotFound(TemplateEngineNotFoundException ex) {
        log.warn("模板引擎未找到: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, ex.getMessage()));
    }

    /**
     * 处理渲染异常 → 500。
     */
    @ExceptionHandler(RenderException.class)
    public ResponseEntity<ApiResponse<Void>> handleRenderException(RenderException ex) {
        log.error("渲染失败: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(500, ex.getMessage()));
    }

    /**
     * 处理 PDF 转换异常 → 502。
     */
    @ExceptionHandler(PdfConversionException.class)
    public ResponseEntity<ApiResponse<Void>> handlePdfConversionException(PdfConversionException ex) {
        log.error("PDF 转换失败: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiResponse.error(502, ex.getMessage()));
    }

    /**
     * 处理请求参数校验异常 → 400，返回字段级错误。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        log.warn("请求参数校验失败: {}", ex.getMessage());
        List<ApiResponse.FieldErrorDto> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ApiResponse.FieldErrorDto(fe.getField(), fe.getDefaultMessage(), fe.getRejectedValue()))
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, "请求参数校验失败", fieldErrors));
    }

    /**
     * 处理安全违规异常（内容净化、路径遍历、文件大小限制等）→ 400。
     */
    @ExceptionHandler(SecurityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleSecurityViolationException(SecurityViolationException ex) {
        log.warn("安全校验失败: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, ex.getMessage()));
    }

    /**
     * 处理其他平台异常 → 400。
     */
    @ExceptionHandler(DocHubException.class)
    public ResponseEntity<ApiResponse<Void>> handleDocHubException(DocHubException ex) {
        log.error("平台异常: code={}, message={}", ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, ex.getMessage()));
    }

    /**
     * 处理 JSON 请求体读取/解析异常（如非法 JSON）→ 400。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleHttpMessageNotReadable(HttpMessageNotReadableException ex) {
        String message = ex.getMessage();
        // 从 Jackson 异常中提取更友好的错误描述
        if (ex.getCause() != null && ex.getCause().getMessage() != null) {
            message = ex.getCause().getMessage();
        }
        log.warn("请求体解析失败: {}", message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, "请求体解析失败: " + message));
    }

    /**
     * 处理未知异常 → 500。*/
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception ex) {
        log.error("未知异常", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(500, "服务器内部错误"));
    }
}
