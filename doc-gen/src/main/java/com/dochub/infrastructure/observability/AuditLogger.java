package com.dochub.infrastructure.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 审计日志记录器。
 * 按租户记录结构化操作日志，支持合规审查。
 */
@Component
public class AuditLogger {

    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("AUDIT");

    /**
     * 记录文档生成操作。
     */
    public void logGenerate(String tenantId, String templateId, String outputFormat,
                             long durationMs, boolean success, String errorMessage) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", LocalDateTime.now().toString());
        entry.put("action", "GENERATE_DOCUMENT");
        entry.put("tenantId", tenantId);
        entry.put("templateId", templateId);
        entry.put("outputFormat", outputFormat);
        entry.put("durationMs", durationMs);
        entry.put("success", success);
        if (errorMessage != null) {
            entry.put("errorMessage", errorMessage);
        }
        AUDIT_LOG.info("AUDIT: {}", entry);
    }

    /**
     * 记录模板上传操作。
     */
    public void logTemplateUpload(String tenantId, String templateId, String templateName,
                                   String templateType, long fileSize) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", LocalDateTime.now().toString());
        entry.put("action", "UPLOAD_TEMPLATE");
        entry.put("tenantId", tenantId);
        entry.put("templateId", templateId);
        entry.put("templateName", templateName);
        entry.put("templateType", templateType);
        entry.put("fileSize", fileSize);
        AUDIT_LOG.info("AUDIT: {}", entry);
    }

    /**
     * 记录模板删除操作。
     */
    public void logTemplateDelete(String tenantId, String templateId) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", LocalDateTime.now().toString());
        entry.put("action", "DELETE_TEMPLATE");
        entry.put("tenantId", tenantId);
        entry.put("templateId", templateId);
        AUDIT_LOG.info("AUDIT: {}", entry);
    }

    /**
     * 记录模板编辑操作。
     */
    public void logTemplateEdit(String tenantId, String templateId, String editAction) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", LocalDateTime.now().toString());
        entry.put("action", "EDIT_TEMPLATE");
        entry.put("tenantId", tenantId);
        entry.put("templateId", templateId);
        entry.put("editAction", editAction);
        AUDIT_LOG.info("AUDIT: {}", entry);
    }
}
