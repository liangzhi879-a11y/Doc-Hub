package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 模板上传请求 DTO。
 */
@Schema(description = "模板上传请求")
public class TemplateUploadRequest {

    @Schema(description = "模板名称", example = "劳动合同模板")
    private String name;

    @Schema(description = "模板类型：word / excel", example = "word")
    private String type;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }
}
