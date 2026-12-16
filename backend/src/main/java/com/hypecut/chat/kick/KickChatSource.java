package com.hypecut.chat.kick;

import com.hypecut.chat.ChatMessage;
import com.hypecut.chat.ChatSource;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.stream.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Kick implementation of {@link ChatSource}.
 * <p>
 * Unlike Twitch (we open a connection and read), Kick PUSHES: we ask Kick's API to send every chat message
 * of a channel to our webhook URL, and {@link KickWebhookController} hands each one to {@link #dispatch}.
 */
@Component
public class KickChatSource implements ChatSource {

    private static final Logger log = LoggerFactory.getLogger(KickChatSource.class);

    private final KickApiClient api;

    /** Who wants the messages of each Kick broadcaster (by Kick's numeric user id). */
    private final Map<Long, Consumer<ChatMessage>> listeners = new ConcurrentHashMap<>();

    public KickChatSource(KickApiClient api) {
        this.api = api;
    }

    @Override
    public Platform platform() {
        return Platform.KICK;
    }

    @Override
    public ChatSubscription subscribe(String channel, Consumer<ChatMessage> onMessage) {
        try {
            long broadcasterId = api.broadcasterUserId(channel);
            listeners.put(broadcasterId, onMessage); // before subscribing: the first webhook may arrive immediately
            String subscriptionId;
            try {
                subscriptionId = api.subscribeToChat(broadcasterId);
            } catch (RuntimeException e) {
                listeners.remove(broadcasterId);
                throw e;
            }
            log.info("Kick chat #{} (user {}) subscribed: {}", channel, broadcasterId, subscriptionId);
            return () -> {
                listeners.remove(broadcasterId);
                try {
                    api.unsubscribe(subscriptionId);
                } catch (RuntimeException e) {
                    log.warn("Could not unsubscribe from Kick chat #{}: {}", channel, e.getMessage());
                }
            };
        } catch (RestClientResponseException e) {
            // Show Kick's own explanation (e.g. "webhook not enabled for app") instead of a 500.
            throw new BadRequestException("Kick refused: " + e.getResponseBodyAsString());
        }
    }

    /** Called by the webhook controller for each verified chat message. */
    void dispatch(KickChatEvent event) {
        Consumer<ChatMessage> listener = listeners.get(event.broadcaster().userId());
        if (listener == null) {
            log.debug("Kick message for a channel we no longer watch: {}", event.broadcaster().channelSlug());
            return;
        }
        listener.accept(new ChatMessage(event.broadcaster().channelSlug(), event.sender().username(),
                event.content(), java.time.Instant.now()));
    }
}
