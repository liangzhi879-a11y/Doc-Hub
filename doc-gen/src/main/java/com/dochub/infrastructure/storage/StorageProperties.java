package com.dochub.infrastructure.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 存储配置属性。
 */
@ConfigurationProperties(prefix = "dochub.storage")
public class StorageProperties {

    /** 存储类型，支持 local / minio */
    private String type = "local";

    /** 本地存储配置 */
    private Local local = new Local();

    /** MinIO 存储配置 */
    private Minio minio = new Minio();

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Local getLocal() {
        return local;
    }

    public void setLocal(Local local) {
        this.local = local;
    }

    public Minio getMinio() {
        return minio;
    }

    public void setMinio(Minio minio) {
        this.minio = minio;
    }

    /**
     * 本地存储配置。
     */
    public static class Local {

        /** 临时文件目录 */
        private String tempDir = System.getProperty("java.io.tmpdir") + "/dochub";

        public String getTempDir() {
            return tempDir;
        }

        public void setTempDir(String tempDir) {
            this.tempDir = tempDir;
        }
    }

    /**
     * MinIO 存储配置。
     */
    public static class Minio {

        /** MinIO 服务端点 */
        private String endpoint = "http://localhost:9000";

        /** 访问密钥 */
        private String accessKey = "minioadmin";

        /** 密钥 */
        private String secretKey = "minioadmin";

        /** 存储桶名称 */
        private String bucket = "doc-platform";

        /** 预签名 URL 有效期 */
        private Duration presignExpiry = Duration.ofHours(1);

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getAccessKey() {
            return accessKey;
        }

        public void setAccessKey(String accessKey) {
            this.accessKey = accessKey;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public String getBucket() {
            return bucket;
        }

        public void setBucket(String bucket) {
            this.bucket = bucket;
        }

        public Duration getPresignExpiry() {
            return presignExpiry;
        }

        public void setPresignExpiry(Duration presignExpiry) {
            this.presignExpiry = presignExpiry;
        }
    }
}
