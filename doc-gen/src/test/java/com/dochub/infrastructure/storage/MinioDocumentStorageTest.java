package com.dochub.infrastructure.storage;

import io.minio.*;
import io.minio.http.Method;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * MinioDocumentStorage 单元测试。
 * <p>
 * 使用 Mock 测试核心逻辑，无需真实 MinIO 服务。
 */
class MinioDocumentStorageTest {

    private MinioClient minioClient;
    private MinioProperties minioProperties;
    private StorageProperties storageProperties;
    private MinioDocumentStorage storage;

    @BeforeEach
    void setUp() throws Exception {
        minioClient = mock(MinioClient.class);
        minioProperties = new MinioProperties();
        minioProperties.setBucket("doc-platform");
        minioProperties.setPresignExpiry(Duration.ofHours(1));

        storageProperties = new StorageProperties();
        storageProperties.setType("minio");

        storage = new MinioDocumentStorage(minioClient, minioProperties, storageProperties);

        // Mock bucketExists 和 makeBucket，确保 @PostConstruct 不报错
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        storage.ensureBucketExists();
    }

    @Test
    void shouldEnsureBucketExistsWhenNotExists() throws Exception {
        // 重新配置 mock：bucket 不存在
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(false);

        storage.ensureBucketExists();

        // 验证 makeBucket 被调用
        verify(minioClient).makeBucket(any(MakeBucketArgs.class));
    }

    @Test
    void shouldNotCreateBucketWhenAlreadyExists() throws Exception {
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);

        storage.ensureBucketExists();

        // 验证 makeBucket 未被调用
        verify(minioClient, never()).makeBucket(any(MakeBucketArgs.class));
    }

    @Test
    void shouldStoreFileAndReturnPathWithTenantPrefix() throws Exception {
        byte[] data = "Hello, MinIO!".getBytes();

        // Mock putObject
        ObjectWriteResponse response = mock(ObjectWriteResponse.class);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenReturn(response);

        String path = storage.store("output", "report.docx", data);

        // 验证路径格式：output/{tenantId}/{yyyyMMdd}/{uuid}.docx
        assertThat(path).startsWith("output/default/");
        assertThat(path).endsWith(".docx");

        // 验证路径包含日期段（8位数字）
        String[] parts = path.split("/");
        assertThat(parts).hasSize(4); // output / tenantId / date / uuid.ext
        assertThat(parts[0]).isEqualTo("output");
        assertThat(parts[1]).isEqualTo("default"); // 当前默认租户 ID
        assertThat(parts[2]).matches("\\d{8}"); // yyyyMMdd 格式
        assertThat(parts[3]).endsWith(".docx");

        // 验证 putObject 被调用
        verify(minioClient).putObject(any(PutObjectArgs.class));
    }

    @Test
    void shouldStoreTemplateWithCorrectPath() throws Exception {
        byte[] data = "template content".getBytes();

        ObjectWriteResponse response = mock(ObjectWriteResponse.class);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenReturn(response);

        String path = storage.store("templates", "contract.docx", data);

        // 验证模板路径格式：templates/{tenantId}/{yyyyMMdd}/{uuid}.docx
        assertThat(path).startsWith("templates/default/");
        assertThat(path).endsWith(".docx");
    }

    @Test
    void shouldLoadFileFromMinio() throws Exception {
        byte[] expectedData = "file content".getBytes();
        InputStream inputStream = new ByteArrayInputStream(expectedData);

        GetObjectResponse getObjectResponse = mock(GetObjectResponse.class);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(getObjectResponse);
        // 使用 spy 来模拟 readAllBytes
        when(getObjectResponse.readAllBytes()).thenReturn(expectedData);

        byte[] loaded = storage.load("output/default/20260101/uuid.docx");

        assertThat(loaded).isEqualTo(expectedData);
        verify(minioClient).getObject(any(GetObjectArgs.class));
    }

    @Test
    void shouldDeleteFileFromMinio() throws Exception {
        // removeObject 返回 void，无需 mock 返回值

        storage.delete("output/default/20260101/uuid.docx");

        verify(minioClient).removeObject(any(RemoveObjectArgs.class));
    }

    @Test
    void shouldGeneratePresignedUrl() throws Exception {
        String expectedUrl = "http://localhost:9000/doc-platform/output/default/20260101/uuid.docx?X-Amz-Algorithm=...";
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn(expectedUrl);

        String url = storage.getPresignedUrl("output/default/20260101/uuid.docx");

        assertThat(url).isEqualTo(expectedUrl);

        // 验证参数传递正确
        ArgumentCaptor<GetPresignedObjectUrlArgs> captor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(minioClient).getPresignedObjectUrl(captor.capture());
    }

    @Test
    void shouldReturnTempDirectoryFromStorageProperties() {
        String tempDir = storage.getTempDirectory();

        assertThat(tempDir).isNotBlank();
    }

    @Test
    void shouldThrowWhenStoreFails() throws Exception {
        when(minioClient.putObject(any(PutObjectArgs.class)))
                .thenThrow(new RuntimeException("MinIO 连接失败"));

        assertThatThrownBy(() -> storage.store("output", "test.docx", "data".getBytes()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("MinIO 文件上传失败");
    }

    @Test
    void shouldThrowWhenLoadFails() throws Exception {
        when(minioClient.getObject(any(GetObjectArgs.class)))
                .thenThrow(new RuntimeException("MinIO 连接失败"));

        assertThatThrownBy(() -> storage.load("nonexistent/path.docx"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("MinIO 文件下载失败");
    }

    @Test
    void shouldThrowWhenDeleteFails() throws Exception {
        doThrow(new RuntimeException("MinIO 连接失败"))
                .when(minioClient).removeObject(any(RemoveObjectArgs.class));

        assertThatThrownBy(() -> storage.delete("nonexistent/path.docx"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("MinIO 文件删除失败");
    }

    @Test
    void shouldThrowWhenPresignedUrlFails() throws Exception {
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenThrow(new RuntimeException("MinIO 连接失败"));

        assertThatThrownBy(() -> storage.getPresignedUrl("nonexistent/path.docx"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("MinIO 预签名 URL 生成失败");
    }

    @Test
    void shouldHandleFileWithoutExtension() throws Exception {
        byte[] data = "no extension".getBytes();

        ObjectWriteResponse response = mock(ObjectWriteResponse.class);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenReturn(response);

        String path = storage.store("output", "README", data);

        // 无扩展名时默认为 .bin
        assertThat(path).endsWith(".bin");
    }

    @Test
    void shouldHandleMultipleDotsInFileName() throws Exception {
        byte[] data = "multi dot file".getBytes();

        ObjectWriteResponse response = mock(ObjectWriteResponse.class);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenReturn(response);

        String path = storage.store("output", "report.2024.final.docx", data);

        // 取最后一个扩展名
        assertThat(path).endsWith(".docx");
    }
}
