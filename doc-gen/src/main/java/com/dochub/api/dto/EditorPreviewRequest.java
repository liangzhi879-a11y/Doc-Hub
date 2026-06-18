package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 编辑器预览请求。
 */
@Schema(description = "编辑器预览请求")
public class EditorPreviewRequest {

    /** 模板标识 */
    @Schema(description = "模板标识", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateId;

    /** 编辑结果（key=regionId, value=修改后的样式属性） */
    @Schema(description = "编辑结果，key 为区域 ID，value 为修改后的样式属性")
    private Map<String, Map<String, Object>> edits;

    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public Map<String, Map<String, Object>> getEdits() { return edits; }
    public void setEdits(Map<String, Map<String, Object>> edits) { this.edits = edits; }
}
