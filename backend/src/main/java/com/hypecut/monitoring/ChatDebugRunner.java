package com.hypecut.monitoring;

import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

/**
 * Dev shortcut: at startup, registers the Twitch live stream of one channel (if needed) and starts monitoring it.
 * Only active when started with --hypecut.chat.debug-channel=<channel>; otherwise Spring ignores this class.
 * The normal way is the API: POST /api/streams/{id}/monitoring.
 */
@Component
@ConditionalOnProperty("hypecut.chat.debug-channel")
class ChatDebugRunner implements ApplicationRunner {

    private final String channel;
    private final StreamService streamService;
    private final ChatMonitoringService monitoringService;

    ChatDebugRunner(@Value("${hypecut.chat.debug-channel}") String channel,
                    StreamService streamService, ChatMonitoringService monitoringService) {
        this.channel = channel;
        this.streamService = streamService;
        this.monitoringService = monitoringService;
    }

    @Override
    public void run(ApplicationArguments args) {
        UUID streamId = streamService.registerIfAbsent(Platform.TWITCH, SourceType.LIVE, channel.toLowerCase(Locale.ROOT));
        monitoringService.start(streamId, null);
    }
}
