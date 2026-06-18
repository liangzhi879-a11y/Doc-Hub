package com.dochub.infrastructure.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * LocalDocumentStorage 单元测试。
 * <p>
 * 测试 store/load/delete 闭环。
 */
class LocalDocumentStorageTest {

    @TempDir
    Path tempDir;

    private LocalDocumentStorage storage;
    private StorageProperties properties;

    @BeforeEach
    void setUp() {
        properties = new StorageProperties();
        properties.setType("local");
        properties.getLocal().setTempDir(tempDir.toString());
        storage = new LocalDocumentStorage(properties);
        storage.ensureTempDirectoryExists();
    }

    @AfterEach
    void tearDown() throws IOException {
        // 清理临时目录
        if (Files.exists(tempDir)) {
            Files.walk(tempDir)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException ignored) {
                        }
                    });
        }
    }

    @Test
    void shouldStoreFileAndReturnPath() {
        byte[] data = "Hello, DocHub!".getBytes();

        String path = storage.store("reports", "test.docx", data);

        assertThat(path).isNotBlank();
        assertThat(Files.exists(Path.of(path))).isTrue();
    }

    @Test
    void shouldLoadStoredFileCorrectly() {
        byte[] data = "Hello, DocHub!".getBytes();
        String path = storage.store("reports", "test.docx", data);

        byte[] loaded = storage.load(path);

        assertThat(loaded).isEqualTo(data);
    }

    @Test
    void shouldDeleteStoredFile() {
        byte[] data = "to be deleted".getBytes();
        String path = storage.store("temp", "delete-me.docx", data);
        assertThat(Files.exists(Path.of(path))).isTrue();

        storage.delete(path);

        assertThat(Files.exists(Path.of(path))).isFalse();
    }

    @Test
    void shouldNotThrowWhenDeletingNonExistentFile() {
        String nonExistentPath = tempDir.resolve("nonexistent.docx").toString();

        // 删除不存在的文件不应抛出异常
        storage.delete(nonExistentPath);
    }

    @Test
    void shouldThrowWhenLoadingNonExistentFile() {
        String nonExistentPath = tempDir.resolve("nonexistent.docx").toString();

        assertThatThrownBy(() -> storage.load(nonExistentPath))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("文件不存在");
    }

    @Test
    void shouldReturnTempDirectory() {
        String tempDirectory = storage.getTempDirectory();

        assertThat(tempDirectory).isEqualTo(tempDir.toString());
    }

    @Test
    void shouldStoreAndLoadBinaryData() {
        byte[] binaryData = new byte[]{0x00, 0x01, 0x02, (byte) 0xFF, (byte) 0xFE};
        String path = storage.store("binary", "data.bin", binaryData);

        byte[] loaded = storage.load(path);

        assertThat(loaded).isEqualTo(binaryData);
    }

    @Test
    void shouldCreateSubDirectoryWhenStoring() {
        byte[] data = "nested file".getBytes();

        String path = storage.store("level1/level2", "nested.docx", data);

        assertThat(path).contains("level1").contains("level2");
        assertThat(Files.exists(Path.of(path))).isTrue();
        assertThat(storage.load(path)).isEqualTo(data);
    }

    @Test
    void shouldEnsureTempDirectoryExistsOnStartup() {
        // 使用一个新的不存在的目录
        Path newTempDir = tempDir.resolve("new-subdir");
        StorageProperties newProps = new StorageProperties();
        newProps.setType("local");
        newProps.getLocal().setTempDir(newTempDir.toString());

        LocalDocumentStorage newStorage = new LocalDocumentStorage(newProps);
        newStorage.ensureTempDirectoryExists();

        assertThat(Files.exists(newTempDir)).isTrue();
    }
}
