package com.dochub.infrastructure.storage;

import io.minio.MinioClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MinIO 客户端配置。
 * <p>
 * 仅在 dochub.storage.type=minio 时激活。
 */
@Configuration
@ConditionalOnProperty(name = "dochub.storage.type", havingValue = "minio")
@EnableConfigurationProperties(MinioProperties.class)
public class MinioConfig {

    /**
     * 创建 MinIO 客户端 Bean。
     *
     * @param props MinIO 配置属性
     * @return MinioClient 实例
     */
    @Bean
    public MinioClient minioClient(MinioProperties props) {
        return MinioClient.builder()
                .endpoint(props.getEndpoint())
                .credentials(props.getAccessKey(), props.getSecretKey())
                .build();
    }
}
