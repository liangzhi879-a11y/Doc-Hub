package com.dochub.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.Filter;

import java.time.LocalDateTime;

/**
 * 文档生成任务实体。
 * 记录每次文档生成任务的状态与结果。
 * 支持 Hibernate Filter 实现租户数据自动过滤。
 */
@Entity
@Table(name = "doc_task", indexes = @Index(name = "idx_task_tenant", columnList = "tenant_id"))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public class DocTaskEntity {

    /** 任务唯一标识（UUID） */
    @Id
    private String id;

    /** 租户标识 */
    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    /** 关联模板标识 */
    @Column(name = "template_id", nullable = false)
    private String templateId;

    /** 任务状态：PENDING / PROCESSING / SUCCESS / FAILED */
    @Column(nullable = false)
    private String status;

    /** 任务进度（0-100） */
    private Integer progress;

    /** 生成产物存储路径（MinIO 路径） */
    @Column(name = "result_path")
    private String resultPath;

    /** 输出格式：docx / xlsx / pdf */
    @Column(name = "output_format")
    private String outputFormat;

    /** 错误信息（失败时记录） */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /** 渲染数据 JSON（异步任务需要持久化） */
    @Column(name = "data_json", columnDefinition = "TEXT")
    private String dataJson;

    /** 创建时间 */
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** 完成时间 */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getProgress() {
        return progress;
    }

    public void setProgress(Integer progress) {
        this.progress = progress;
    }

    public String getResultPath() {
        return resultPath;
    }

    public void setResultPath(String resultPath) {
        this.resultPath = resultPath;
    }

    public String getOutputFormat() {
        return outputFormat;
    }

    public void setOutputFormat(String outputFormat) {
        this.outputFormat = outputFormat;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public String getDataJson() {
        return dataJson;
    }

    public void setDataJson(String dataJson) {
        this.dataJson = dataJson;
    }
}
