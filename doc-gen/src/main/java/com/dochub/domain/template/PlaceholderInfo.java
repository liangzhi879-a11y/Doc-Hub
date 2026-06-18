package com.dochub.domain.template;

/**
 * 占位符信息。
 * 描述模板中提取出的单个占位符的元数据。
 */
public class PlaceholderInfo {

    /** 占位符名称，如 "companyName" */
    private final String name;
    /** 推测类型：string / number / array / object */
    private final String type;
    /** 在模板中的位置描述，如 "段落3第2行" */
    private final String path;

    public PlaceholderInfo(String name, String type, String path) {
        this.name = name;
        this.type = type;
        this.path = path;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public String getPath() {
        return path;
    }
}
