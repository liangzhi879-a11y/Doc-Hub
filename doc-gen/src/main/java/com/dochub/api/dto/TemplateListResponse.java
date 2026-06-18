package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 模板列表响应 DTO。
 */
@Schema(description = "模板列表响应")
public class TemplateListResponse {

    @Schema(description = "模板列表")
    private List<TemplateDetailResponse> templates;

    @Schema(description = "总数")
    private long total;

    public TemplateListResponse() {
    }

    public TemplateListResponse(List<TemplateDetailResponse> templates, long total) {
        this.templates = templates;
        this.total = total;
    }

    public List<TemplateDetailResponse> getTemplates() {
        return templates;
    }

    public void setTemplates(List<TemplateDetailResponse> templates) {
        this.templates = templates;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }
}
