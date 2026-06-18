package com.dochub.application;

import com.dochub.domain.exception.TemplateNotFoundException;
import com.dochub.infrastructure.observability.DocumentGenerationMetrics;
import com.dochub.infrastructure.persistence.entity.TemplateMetaEntity;
import com.dochub.infrastructure.persistence.repository.TemplateMetaRepository;
import com.dochub.infrastructure.storage.DocumentStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Service;

/**
 * 模板缓存服务。
 * 使用 Caffeine 缓存模板文件字节数据，减少重复存储读取。
 */
@Service
public class TemplateCacheService {

    private static final Logger log = LoggerFactory.getLogger(TemplateCacheService.class);

    private final TemplateMetaRepository templateMetaRepository;
    private final DocumentStorage documentStorage;
    private final DocumentGenerationMetrics metrics;
    private final CacheManager cacheManager;

    public TemplateCacheService(TemplateMetaRepository templateMetaRepository,
                                DocumentStorage documentStorage,
                                DocumentGenerationMetrics metrics,
                                CacheManager cacheManager) {
        this.templateMetaRepository = templateMetaRepository;
        this.documentStorage = documentStorage;
        this.metrics = metrics;
        this.cacheManager = cacheManager;
    }

    /**
     * 获取模板文件字节数据（带缓存）。
     *
     * @param templateId 模板唯一标识
     * @return 模板文件字节数据
     */
    @Cacheable(value = "templateData", key = "#templateId")
    public byte[] getTemplateData(String templateId) {
        log.debug("缓存未命中，从存储加载模板: id={}", templateId);
        TemplateMetaEntity entity = templateMetaRepository.findById(templateId)
                .orElseThrow(() -> new TemplateNotFoundException("模板不存在: " + templateId));
        byte[] data = documentStorage.load(entity.getFilePath());
        updateCacheSizeFromCacheManager();
        return data;
    }

    /**
     * 清除模板缓存。
     *
     * @param templateId 模板唯一标识
     */
    @CacheEvict(value = "templateData", key = "#templateId")
    public void evictTemplateData(String templateId) {
        log.debug("清除模板缓存: id={}", templateId);
        updateCacheSizeFromCacheManager();
    }

    /**
     * 从 CacheManager 获取 Caffeine 缓存估算大小并更新指标。
     */
    private void updateCacheSizeFromCacheManager() {
        Cache cache = cacheManager.getCache("templateData");
        if (cache instanceof CaffeineCache caffeineCache) {
            metrics.updateCacheSize(caffeineCache.getNativeCache().estimatedSize());
        }
    }
}
