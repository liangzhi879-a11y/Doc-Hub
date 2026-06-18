package com.dochub.application.task;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步任务配置。
 * 配置文档生成专用的线程池。
 */
@Configuration
@EnableAsync
public class AsyncTaskConfig {

    /**
     * 文档生成线程池。
     * <p>
     * 核心线程数 10，最大线程数 50，队列容量 100，
     * 拒绝策略为 CallerRunsPolicy（由调用线程执行）。
     */
    @Bean("docGenTaskExecutor")
    public ThreadPoolTaskExecutor docGenTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(50);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("doc-gen-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
