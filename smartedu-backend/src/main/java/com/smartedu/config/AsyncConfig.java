package com.smartedu.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * 异步线程池配置。
 *
 * <p>系统错误日志使用独立的有界线程池，避免与 AI 分析等长任务互相排队，
 * 也避免 500 风暴时无界堆积拖垮内存。</p>
 */
@Configuration
public class AsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    @Bean(name = "errorLogExecutor")
    public Executor errorLogExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("error-log-");
        executor.setRejectedExecutionHandler((task, pool) ->
                log.warn("系统错误日志队列已满，丢弃一条记录"));
        executor.initialize();
        return executor;
    }
}
