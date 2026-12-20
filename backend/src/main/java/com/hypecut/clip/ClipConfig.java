package com.hypecut.clip;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Background processing for clips.
 * <p>
 * Encoding video is heavy for the CPU: ONE worker thread encodes clips one after the other,
 * the others wait in a queue. The HTTP request never waits for FFmpeg.
 */
@Configuration
@EnableAsync
@EnableConfigurationProperties(ClipProperties.class)
public class ClipConfig {

    public static final String CLIP_EXECUTOR = "clipExecutor";

    @Bean(CLIP_EXECUTOR)
    ThreadPoolTaskExecutor clipExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("clip-");
        return executor;
    }
}
