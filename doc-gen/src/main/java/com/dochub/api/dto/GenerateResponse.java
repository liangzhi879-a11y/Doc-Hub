package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 文档生成响应。
 */
@Schema(description = "文档生成响应")
public class GenerateResponse {

    /** 文件预签名 URL（同步生成时返回，MinIO 模式有效） */
    @Schema(description = "文件预签名 URL")
    private String fileUrl;

    /** 文件下载 URL（同步生成时返回，Local 模式使用） */
    @Schema(description = "文件下载 URL（Local 存储模式使用）")
    private String downloadUrl;

    /** 文件大小（字节） */
    @Schema(description = "文件大小（字节）")
    private Long fileSize;

    /** 任务标识（异步生成时返回） */
    @Schema(description = "任务标识")
    private String taskId;

    /** 文件 Base64 编码（可选，用于 Dify 插件小文件传递） */
    @Schema(description = "文件 Base64 编码（可选，用于 Dify 插件小文件传递）")
    private String fileBase64;

    public GenerateResponse() {
    }

    public GenerateResponse(String fileUrl, Long fileSize, String taskId) {
        this.fileUrl = fileUrl;
        this.fileSize = fileSize;
        this.taskId = taskId;
    }

    /** 创建同步生成成功的响应 */
    public static GenerateResponse syncSuccess(String fileUrl, long fileSize) {
        return new GenerateResponse(fileUrl, fileSize, null);
    }

    /** 创建同步生成成功的响应（含本地下载 URL） */
    public static GenerateResponse syncSuccess(String fileUrl, String downloadUrl, long fileSize) {
        GenerateResponse r = new GenerateResponse(fileUrl, fileSize, null);
        r.downloadUrl = downloadUrl;
        return r;
    }

    /** 创建同步生成成功的响应（含本地下载 URL 和 Base64） */
    public static GenerateResponse syncSuccessWithBase64(String fileUrl, String downloadUrl, long fileSize, String fileBase64) {
        GenerateResponse r = new GenerateResponse(fileUrl, fileSize, null);
        r.downloadUrl = downloadUrl;
        r.fileBase64 = fileBase64;
        return r;
    }

    /** 创建异步生成已提交的响应 */
    public static GenerateResponse asyncSubmitted(String taskId) {
        return new GenerateResponse(null, null, taskId);
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getFileBase64() {
        return fileBase64;
    }

    public void setFileBase64(String fileBase64) {
        this.fileBase64 = fileBase64;
    }
}
