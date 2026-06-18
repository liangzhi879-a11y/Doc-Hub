package com.dochub.domain.template;

import java.util.Map;

/**
 * 渲染请求。
 * 封装模板渲染所需的全部输入。
 */
public class RenderRequest {

    /** 模板描述符 */
    private final TemplateDescriptor templateDescriptor;
    /** 模板文件原始字节 */
    private final byte[] templateData;
    /** 渲染数据 */
    private final Map<String, Object> data;
    /** 输出格式：docx / xlsx / pdf */
    private final String outputFormat;

    public RenderRequest(TemplateDescriptor templateDescriptor, byte[] templateData,
                         Map<String, Object> data, String outputFormat) {
        this.templateDescriptor = templateDescriptor;
        this.templateData = templateData;
        this.data = data;
        this.outputFormat = outputFormat;
    }

    public TemplateDescriptor getTemplateDescriptor() {
        return templateDescriptor;
    }

    public byte[] getTemplateData() {
        return templateData;
    }

    public Map<String, Object> getData() {
        return data;
    }

    public String getOutputFormat() {
        return outputFormat;
    }
}
