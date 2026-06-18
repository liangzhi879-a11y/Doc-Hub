package com.dochub.infrastructure.storage;

/**
 * 文档存储抽象。
 * <p>
 * 本期提供本地临时文件实现，S2 替换为 MinIO 实现。
 */
public interface DocumentStorage {

    /**
     * 存储文件，返回存储路径/标识。
     *
     * @param directory 子目录名
     * @param fileName  文件名
     * @param data      文件字节数据
     * @return 文件存储路径
     */
    String store(String directory, String fileName, byte[] data);

    /**
     * 读取文件。
     *
     * @param path 文件存储路径
     * @return 文件字节数据
     */
    byte[] load(String path);

    /**
     * 删除文件。
     *
     * @param path 文件存储路径
     */
    void delete(String path);

    /**
     * 获取临时文件目录（用于引擎渲染中间文件）。
     *
     * @return 临时目录路径
     */
    String getTempDirectory();

    /**
     * 获取预签名 URL（用于对象存储的临时访问链接）。
     * <p>
     * 默认实现返回空字符串，本地存储无需预签名。
     * MinIO 实现会覆盖此方法返回有效的预签名 URL。
     *
     * @param path 文件存储路径
     * @return 预签名 URL 字符串，本地存储默认返回空字符串
     */
    default String getPresignedUrl(String path) {
        return "";
    }
}
