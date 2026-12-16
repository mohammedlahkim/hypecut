package com.hypecut.chat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Temporary dev helper: at startup, connects to the chat of one channel.
 * Only active when started with --hypecut.chat.debug-channel=<channel>; otherwise Spring ignores this class.
 */
@Component
@ConditionalOnProperty("hypecut.chat.debug-channel")
class ChatDebugRunner implements ApplicationRunner {

    private final String channel;
    private final ChatActivityAggregator aggregator;

    // Spring gives us the aggregator it created (dependency injection).
    ChatDebugRunner(@Value("${hypecut.chat.debug-channel}") String channel, ChatActivityAggregator aggregator) {
        this.channel = channel;
        this.aggregator = aggregator;
    }

    @Override
    public void run(ApplicationArguments args) {
        // "aggregator::record" = "for each message, call aggregator.record(message)"
        new TwitchChatClient(aggregator::record).connect(channel);
    }
}
