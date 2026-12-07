package com.smartedu.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AsyncConfigTest {

    @Test
    void errorLogExecutorIsBounded() {
        AsyncConfig config = new AsyncConfig();
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) config.errorLogExecutor();

        assertEquals(1, executor.getCorePoolSize());
        assertEquals(2, executor.getMaxPoolSize());
        assertEquals(1000, executor.getQueueCapacity());
        executor.shutdown();
    }
}
