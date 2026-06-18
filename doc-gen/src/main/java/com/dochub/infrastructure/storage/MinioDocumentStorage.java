package com.dochub.infrastructure.storage;

import com.dochub.domain.tenant.TenantContext;
import io.minio.*;
import io.minio.http.Method;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * MinIO 对象存储实现。
 * <p>
 * 使用 MinIO 作为文档存储后端，支持按租户前缀存储和预签名 URL。
 * 存储路径规则：
 * <ul>
 *   <li>模板：templates/{tenantId}/{type}/{fileName}</li>
 *   <li>产物：output/{tenantId}/{yyyyMMdd}/{uuid}.{ext}</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "dochub.storage.type", havingValue = "minio")
public class MinioDocumentStorage implements DocumentStorage {

    private static final Logger log = LoggerFactory.getLogger(MinioDocumentStorage.class);

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;
    private final StorageProperties storageProperties;

    public MinioDocumentStorage(MinioClient minioClient,
                                MinioProperties minioProperties,
                                StorageProperties storageProperties) {
        this.minioClient = minioClient;
        this.minioProperties = minioProperties;
        this.storageProperties = storageProperties;
    }

    /**
     * 启动时确保存储桶存在。
     */
    @PostConstruct
    void ensureBucketExists() {
        String bucket = minioProperties.getBucket();
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                    .bucket(bucket)
                    .build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder()
                        .bucket(bucket)
                        .build());
                log.info("创建 MinIO 存储桶 [bucket={}]", bucket);
            } else {
                log.info("MinIO 存储桶已存在 [bucket={}]", bucket);
            }
        } catch (Exception e) {
            throw new IllegalStateException("无法初始化 MinIO 存储桶: " + bucket, e);
        }
    }

    @Override
    public String store(String directory, String fileName, byte[] data) {
        // 构造对象路径：{directory}/{tenantId}/{yyyyMMdd}/{uuid}.{ext}
        String tenantId = getCurrentTenantId();
        String datePart = LocalDate.now().format(DATE_FORMAT);
        String ext = extractExtension(fileName);
        String objectName = String.format("%s/%s/%s/%s.%s", directory, tenantId, datePart,
                UUID.randomUUID(), ext);

        try {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(objectName)
                    .stream(new ByteArrayInputStream(data), data.length, -1)
                    .contentType(guessContentType(fileName))
                    .build());
            log.debug("文件已上传至 MinIO [bucket={}, object={}]", minioProperties.getBucket(), objectName);
            return objectName;
        } catch (Exception e) {
            throw new RuntimeException("MinIO 文件上传失败 [directory=" + directory
                    + ", fileName=" + fileName + "]", e);
        }
    }

    @Override
    public byte[] load(String path) {
        try {
            try (var stream = minioClient.getObject(GetObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(path)
                    .build())) {
                byte[] data = stream.readAllBytes();
                log.debug("从 MinIO 下载文件 [bucket={}, object={}, size={}]",
                        minioProperties.getBucket(), path, data.length);
                return data;
            }
        } catch (Exception e) {
            throw new RuntimeException("MinIO 文件下载失败 [path=" + path + "]", e);
        }
    }

    @Override
    public void delete(String path) {
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(path)
                    .build());
            log.debug("从 MinIO 删除文件 [bucket={}, object={}]", minioProperties.getBucket(), path);
        } catch (Exception e) {
            throw new RuntimeException("MinIO 文件删除失败 [path=" + path + "]", e);
        }
    }

    @Override
    public String getTempDirectory() {
        // MinIO 不需要本地临时目录，但接口要求返回，使用系统临时目录
        return storageProperties.getLocal().getTempDir();
    }

    @Override
    public String getPresignedUrl(String path) {
        try {
            long expirySeconds = minioProperties.getPresignExpiry().toSeconds();
            String url = minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(path)
                    .method(Method.GET)
                    .expiry((int) expirySeconds, TimeUnit.SECONDS)
                    .build());
            log.debug("生成预签名 URL [object={}, expiry={}s]", path, expirySeconds);
            return url;
        } catch (Exception e) {
            throw new RuntimeException("MinIO 预签名 URL 生成失败 [path=" + path + "]", e);
        }
    }

    /**
     * 获取当前租户 ID。
     * 从 TenantContext 获取当前请求关联的租户标识，
     * 未设置时回退到 "default"。
     *
     * @return 租户 ID
     */
    private String getCurrentTenantId() {
        String tenantId = TenantContext.getTenantId();
        return tenantId != null ? tenantId : "default";
    }

    /**
     * 提取文件扩展名。
     *
     * @param fileName 文件名
     * @return 扩展名（不含点号），无扩展名时返回 "bin"
     */
    private String extractExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex >= 0 && dotIndex < fileName.length() - 1) {
            return fileName.substring(dotIndex + 1);
        }
        return "bin";
    }

    /**
     * 根据文件名猜测 Content-Type。
     *
     * @param fileName 文件名
     * @return MIME 类型
     */
    private String guessContentType(String fileName) {
        if (fileName.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        } else if (fileName.endsWith(".xlsx")) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        } else if (fileName.endsWith(".pdf")) {
            return "application/pdf";
        } else if (fileName.endsWith(".html")) {
            return "text/html";
        }
        return "application/octet-stream";
    }
}
