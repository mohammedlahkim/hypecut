package com.hypecut.chat;

import com.hypecut.stream.Platform;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

/** Twitch implementation of {@link ChatSource}: one anonymous WebSocket connection per channel. */
@Component
class TwitchChatSource implements ChatSource {

    @Override
    public Platform platform() {
        return Platform.TWITCH;
    }

    @Override
    public ChatSubscription subscribe(String channel, Consumer<ChatMessage> onMessage) {
        TwitchChatClient client = new TwitchChatClient(onMessage);
        client.connect(channel);
        return client::close; // "to stop, call client.close()"
    }
}
