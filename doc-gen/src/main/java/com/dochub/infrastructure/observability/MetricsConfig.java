package com.dochub.infrastructure.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 指标配置。
 * 注册文档生成相关自定义指标。
 */
@Configuration
public class MetricsConfig {

    public static final String METRIC_GENERATE_DURATION = "doc.generate.duration";
    public static final String METRIC_GENERATE_ERRORS = "doc.generate.errors";
    public static final String METRIC_TEMPLATE_CACHE_SIZE = "doc.template.cache.size";

    @Bean
    public Timer.Builder generateTimerBuilder(MeterRegistry registry) {
        return Timer.builder(METRIC_GENERATE_DURATION)
                .description("文档生成耗时")
                .publishPercentileHistogram()
                .publishPercentiles(0.5, 0.9, 0.99);
    }

    @Bean
    public Counter generateErrorsCounter(MeterRegistry registry) {
        return Counter.builder(METRIC_GENERATE_ERRORS)
                .description("文档生成错误总数")
                .register(registry);
    }

    @Bean
    public AtomicLong templateCacheSizeGauge(MeterRegistry registry) {
        AtomicLong cacheSize = new AtomicLong(0);
        Gauge.builder(METRIC_TEMPLATE_CACHE_SIZE, cacheSize, AtomicLong::doubleValue)
                .description("模板缓存大小")
                .register(registry);
        return cacheSize;
    }
}
