package com.dochub.domain.template;

/**
 * 渲染结果。
 * 封装模板渲染后的输出。
 */
public class RenderResult {

    /** 输出文件字节 */
    private final byte[] outputData;
    /** 输出格式：docx / xlsx / pdf */
    private final String outputFormat;
    /** 输出文件名 */
    private final String fileName;

    public RenderResult(byte[] outputData, String outputFormat, String fileName) {
        this.outputData = outputData;
        this.outputFormat = outputFormat;
        this.fileName = fileName;
    }

    public byte[] getOutputData() {
        return outputData;
    }

    public String getOutputFormat() {
        return outputFormat;
    }

    public String getFileName() {
        return fileName;
    }
}
