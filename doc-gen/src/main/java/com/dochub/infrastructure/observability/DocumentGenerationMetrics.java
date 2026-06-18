package com.dochub.infrastructure.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 文档生成指标埋点。
 * 包装 MeterRegistry 提供便捷的指标记录方法。
 */
@Component
public class DocumentGenerationMetrics {

    private final MeterRegistry registry;
    private final Counter errorsCounter;
    private final AtomicLong cacheSizeGauge;

    public DocumentGenerationMetrics(MeterRegistry registry,
                                      Counter generateErrorsCounter,
                                      AtomicLong templateCacheSizeGauge) {
        this.registry = registry;
        this.errorsCounter = generateErrorsCounter;
        this.cacheSizeGauge = templateCacheSizeGauge;
    }

    /**
     * 记录一次生成耗时。
     */
    public void recordGenerateDuration(String templateType, String outputFormat, Duration duration) {
        Timer.builder(MetricsConfig.METRIC_GENERATE_DURATION)
                .description("文档生成耗时")
                .tag("templateType", templateType)
                .tag("outputFormat", outputFormat)
                .publishPercentileHistogram()
                .register(registry)
                .record(duration);
    }

    /**
     * 记录一次生成错误。
     */
    public void recordGenerateError(String templateType, String errorType) {
        Counter.builder(MetricsConfig.METRIC_GENERATE_ERRORS)
                .description("文档生成错误总数")
                .tag("templateType", templateType)
                .tag("errorType", errorType)
                .register(registry)
                .increment();
    }

    /**
     * 更新模板缓存大小指标。
     */
    public void updateCacheSize(long size) {
        cacheSizeGauge.set(size);
    }
}
