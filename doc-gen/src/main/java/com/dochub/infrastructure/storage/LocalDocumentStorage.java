package com.dochub.infrastructure.storage;

import com.dochub.domain.exception.StorageException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地临时文件存储实现。
 * <p>
 * 使用配置的本地目录存储文件，适用于单机开发和测试环境。
 */
@Component
@ConditionalOnProperty(name = "dochub.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalDocumentStorage implements DocumentStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalDocumentStorage.class);

    private final StorageProperties storageProperties;

    public LocalDocumentStorage(StorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    /**
     * 启动时确保临时目录存在。
     */
    @PostConstruct
    void ensureTempDirectoryExists() {
        Path tempDir = Paths.get(storageProperties.getLocal().getTempDir());
        try {
            if (!Files.exists(tempDir)) {
                Files.createDirectories(tempDir);
                log.info("创建文档临时目录 [path={}]", tempDir.toAbsolutePath());
            }
        } catch (IOException e) {
            throw new IllegalStateException("无法创建临时目录: " + tempDir.toAbsolutePath(), e);
        }
    }

    @Override
    public String store(String directory, String fileName, byte[] data) {
        try {
            Path dirPath = Paths.get(storageProperties.getLocal().getTempDir(), directory);
            Files.createDirectories(dirPath);
            Path filePath = dirPath.resolve(fileName);
            Files.write(filePath, data);
            log.debug("文件已存储 [path={}]", filePath.toAbsolutePath());
            return filePath.toString();
        } catch (IOException e) {
            throw new StorageException("文件存储失败 [directory=" + directory + ", fileName=" + fileName + "]", e);
        }
    }

    @Override
    public byte[] load(String path) {
        try {
            Path filePath = Paths.get(path);
            if (!Files.exists(filePath)) {
                throw new StorageException("文件不存在 [path=" + path + "]");
            }
            return Files.readAllBytes(filePath);
        } catch (StorageException e) {
            throw e; // 不包装已定义的异常
        } catch (IOException e) {
            throw new StorageException("文件读取失败 [path=" + path + "]", e);
        }
    }

    @Override
    public void delete(String path) {
        try {
            Path filePath = Paths.get(path);
            Files.deleteIfExists(filePath);
            log.debug("文件已删除 [path={}]", filePath.toAbsolutePath());
        } catch (IOException e) {
            throw new StorageException("文件删除失败 [path=" + path + "]", e);
        }
    }

    @Override
    public String getTempDirectory() {
        return storageProperties.getLocal().getTempDir();
    }
}
