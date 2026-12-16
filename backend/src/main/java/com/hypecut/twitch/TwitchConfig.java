package com.hypecut.twitch;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableConfigurationProperties(TwitchProperties.class)
class TwitchConfig {

    static final String TWITCH_EXECUTOR = "twitchExecutor";

    /** Twitch calls run here: never on the 5-second hype thread, never behind a long FFmpeg encode. */
    @Bean(TWITCH_EXECUTOR)
    ThreadPoolTaskExecutor twitchExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("twitch-");
        return executor;
    }
}
