package com.hypecut.monitoring;

import com.hypecut.account.AccountService;
import com.hypecut.chat.ChatActivityAggregator;
import com.hypecut.chat.ChatSource;
import com.hypecut.chat.ChatSource.ChatSubscription;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamDeletedEvent;
import com.hypecut.stream.StreamResponse;
import com.hypecut.stream.StreamService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Starts and stops watching the live chat of registered streams.
 * <p>
 * It picks the {@link ChatSource} matching the stream's platform: this class never contains
 * Twitch- or Kick-specific code.
 */
@Service
public class ChatMonitoringService {

    private static final Logger log = LoggerFactory.getLogger(ChatMonitoringService.class);

    private final StreamService streamService;
    private final ChatActivityAggregator aggregator;
    private final AccountService accounts;
    private final Map<Platform, ChatSource> sources = new EnumMap<>(Platform.class);

    /** Streams being watched right now. Concurrent: HTTP requests may start/stop streams at the same time. */
    private final Map<UUID, ChatSubscription> active = new ConcurrentHashMap<>();

    // Spring injects EVERY bean implementing ChatSource (Twitch today, Kick tomorrow) in this list.
    public ChatMonitoringService(StreamService streamService, ChatActivityAggregator aggregator, List<ChatSource> sources,
                                 AccountService accounts) {
        this.streamService = streamService;
        this.accounts = accounts;
        this.aggregator = aggregator;
        sources.forEach(source -> this.sources.put(source.platform(), source));
    }

    /**
     * Starts watching a stream's chat. Does nothing if it is already watched.
     * Opening a new chat costs one free try of {@code chargedTo} (nothing with a plan); null = an internal start
     * that costs nothing (the debug runner).
     */
    public MonitoringStatus start(UUID streamId, UUID chargedTo) {
        StreamResponse stream = streamService.get(streamId); // 404 if unknown
        // A YouTube "watch?v=" link looks like a VOD but may be live: the YouTube source checks it for real.
        if (stream.sourceType() != SourceType.LIVE && stream.platform() != Platform.YOUTUBE) {
            throw new BadRequestException("Only LIVE streams have a live chat to monitor (this one is a %s)"
                    .formatted(stream.sourceType()));
        }
        ChatSource source = sources.get(stream.platform());
        if (source == null) {
            throw new BadRequestException("Live chat monitoring is not available for %s yet".formatted(stream.platform()));
        }
        active.computeIfAbsent(streamId, id -> {
            log.info("Start monitoring {} chat #{}", stream.platform(), stream.externalId());
            // Open first, charge after: a chat that cannot be opened (a video that is not live...) costs no try.
            ChatSubscription subscription = source.subscribe(stream.externalId(), message -> aggregator.record(id, message));
            if (chargedTo != null) {
                try {
                    accounts.useTry(chargedTo); // 402 when the free tries are used and there is no plan
                } catch (RuntimeException e) {
                    subscription.close();
                    throw e;
                }
            }
            return subscription;
        });
        return new MonitoringStatus(true);
    }

    /** Stops watching. Does nothing if it was not watched. */
    public MonitoringStatus stop(UUID streamId) {
        ChatSubscription subscription = active.remove(streamId);
        if (subscription != null) {
            subscription.close();
            log.info("Stop monitoring stream {}", streamId);
        }
        return new MonitoringStatus(false);
    }

    public MonitoringStatus status(UUID streamId) {
        streamService.get(streamId); // 404 if unknown
        return new MonitoringStatus(active.containsKey(streamId));
    }

    /** A deleted stream must not keep its chat connection open. */
    @EventListener
    void onStreamDeleted(StreamDeletedEvent event) {
        stop(event.streamId());
    }

    /** When the application shuts down, close every chat connection cleanly. */
    @PreDestroy
    void stopAll() {
        active.keySet().forEach(this::stop);
    }
}
