package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 任务状态查询响应。
 */
@Schema(description = "任务状态查询响应")
public class TaskStatusResponse {

    /** 任务标识 */
    @Schema(description = "任务标识")
    private String taskId;

    /** 任务状态：PENDING / PROCESSING / SUCCESS / FAILED */
    @Schema(description = "任务状态", example = "SUCCESS")
    private String status;

    /** 任务进度（0-100） */
    @Schema(description = "任务进度（0-100）", example = "100")
    private Integer progress;

    /** 文件预签名 URL（成功时返回） */
    @Schema(description = "文件预签名 URL")
    private String fileUrl;

    /** 错误信息（失败时返回） */
    @Schema(description = "错误信息")
    private String errorMessage;

    public TaskStatusResponse() {
    }

    public TaskStatusResponse(String taskId, String status, Integer progress,
                              String fileUrl, String errorMessage) {
        this.taskId = taskId;
        this.status = status;
        this.progress = progress;
        this.fileUrl = fileUrl;
        this.errorMessage = errorMessage;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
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

    public String getFileUrl() {
        return fileUrl;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
