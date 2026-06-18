package com.dochub.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 编辑器保存请求。
 */
@Schema(description = "编辑器保存请求")
public class EditorSaveRequest {

    /** 模板标识 */
    @Schema(description = "模板标识", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateId;

    /** 保存策略：overwrite（覆盖）或 new_version（新版本） */
    @Schema(description = "保存策略：overwrite 或 new_version", defaultValue = "overwrite")
    private String saveStrategy = "overwrite";

    /** 编辑结果（key=regionId, value=修改后的样式属性） */
    @Schema(description = "编辑结果，key 为区域 ID，value 为修改后的样式属性")
    private Map<String, Map<String, Object>> edits;

    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public String getSaveStrategy() { return saveStrategy; }
    public void setSaveStrategy(String saveStrategy) { this.saveStrategy = saveStrategy; }
    public Map<String, Map<String, Object>> getEdits() { return edits; }
    public void setEdits(Map<String, Map<String, Object>> edits) { this.edits = edits; }
}
