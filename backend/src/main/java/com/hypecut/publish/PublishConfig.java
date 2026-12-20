package com.hypecut.publish;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
@EnableConfigurationProperties(PublishProperties.class)
class PublishConfig {

    static final String PUBLISH_EXECUTOR = "publishExecutor";

    /** Sending a video takes long and uses no CPU: its own threads, so FFmpeg never waits behind a slow upload. */
    @Bean(PUBLISH_EXECUTOR)
    ThreadPoolTaskExecutor publishExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("publish-");
        return executor;
    }

    /** A platform that stops answering must not hold a thread forever. */
    static RestClient.Builder http() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build());
        factory.setReadTimeout(Duration.ofMinutes(10));
        return RestClient.builder().requestFactory(factory);
    }
}
