package com.dochub.domain.editor;

import java.util.List;

/**
 * 编辑器配置。
 * 包含模板的可编辑区域列表和模板基本信息。
 */
public class EditorConfig {

    /** 模板标识 */
    private final String templateId;
    /** 模板名称 */
    private final String templateName;
    /** 模板类型（word/excel） */
    private final String templateType;
    /** 可编辑区域列表 */
    private final List<EditableRegion> regions;
    /** 模板版本号 */
    private final int version;

    public EditorConfig(String templateId, String templateName, String templateType,
                        List<EditableRegion> regions, int version) {
        this.templateId = templateId;
        this.templateName = templateName;
        this.templateType = templateType;
        this.regions = regions;
        this.version = version;
    }

    public String getTemplateId() { return templateId; }
    public String getTemplateName() { return templateName; }
    public String getTemplateType() { return templateType; }
    public List<EditableRegion> getRegions() { return regions; }
    public int getVersion() { return version; }
}
