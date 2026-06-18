package com.dochub.infrastructure.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 文档哈希存证服务。
 * 对生成的文档计算哈希值，用于完整性校验和合规存证。
 */
@Service
public class HashIntegrityService {

    private static final Logger log = LoggerFactory.getLogger(HashIntegrityService.class);

    private final SecurityProperties properties;

    public HashIntegrityService(SecurityProperties properties) {
        this.properties = properties;
    }

    /**
     * 计算文档哈希。
     * 如果哈希存证未启用，返回 null。
     *
     * @param data 文档字节数据
     * @return 哈希十六进制字符串，或 null（未启用时）
     */
    public String computeHash(byte[] data) {
        if (!properties.getHashIntegrity().isEnabled()) {
            return null;
        }

        try {
            String algorithm = properties.getHashIntegrity().getAlgorithm();
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] hashBytes = digest.digest(data);
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            log.error("不支持的哈希算法: {}", properties.getHashIntegrity().getAlgorithm(), e);
            return null;
        }
    }

    /**
     * 校验文档哈希。
     *
     * @param data 文档字节数据
     * @param expectedHash 期望的哈希值
     * @return true 如果哈希匹配
     */
    public boolean verifyHash(byte[] data, String expectedHash) {
        String actualHash = computeHash(data);
        if (actualHash == null || expectedHash == null) {
            return false;
        }
        return actualHash.equalsIgnoreCase(expectedHash);
    }
}
