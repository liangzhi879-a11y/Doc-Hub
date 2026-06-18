package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 文档生成请求。
 */
@Schema(description = "文档生成请求")
public class GenerateRequest {

    /** 模板标识 */
    @Schema(description = "模板标识", example = "tpl-001", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateId;

    /** 输出格式：docx / xlsx / pdf */
    @Schema(description = "输出格式：docx / xlsx / pdf", example = "docx", requiredMode = Schema.RequiredMode.REQUIRED)
    private String outputFormat;

    /** 渲染数据 */
    @Schema(description = "渲染数据（JSON 对象）", requiredMode = Schema.RequiredMode.REQUIRED)
    private Map<String, Object> dataJson;

    /** 是否异步生成 */
    @Schema(description = "是否异步生成", example = "false", defaultValue = "false")
    private Boolean async = false;

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getOutputFormat() {
        return outputFormat;
    }

    public void setOutputFormat(String outputFormat) {
        this.outputFormat = outputFormat;
    }

    public Map<String, Object> getDataJson() {
        return dataJson;
    }

    public void setDataJson(Map<String, Object> dataJson) {
        this.dataJson = dataJson;
    }

    public Boolean getAsync() {
        return async;
    }

    public void setAsync(Boolean async) {
        this.async = async;
    }
}
