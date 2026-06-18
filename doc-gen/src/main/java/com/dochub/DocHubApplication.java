package com.dochub;

import com.dochub.infrastructure.pdf.GotenbergProperties;
import com.dochub.infrastructure.storage.StorageProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * DOC-Hub（文枢）智能文档生成平台启动类。
 */
@SpringBootApplication
@EnableConfigurationProperties({GotenbergProperties.class, StorageProperties.class})
public class DocHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocHubApplication.class, args);
    }
}
