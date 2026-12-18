package com.hypecut.hype;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pushes hype results to the browsers watching a stream, with Server-Sent Events (SSE).
 * <p>
 * SSE = an HTTP response that never ends: the server writes a new "event" into it whenever it wants.
 * One-way (server → browser) is all the dashboard needs, so it is simpler than a WebSocket,
 * and the browser's EventSource reconnects by itself if the connection drops.
 */
@Component
public class HypeLiveFeed {

    private static final Logger log = LoggerFactory.getLogger(HypeLiveFeed.class);

    /** After this, the browser silently reconnects: it avoids keeping dead connections forever. */
    private static final long TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

    /** Open browser connections, per stream. Thread-safe: HTTP threads add, the scheduler thread sends. */
    private final Map<UUID, List<SseEmitter>> subscribers = new ConcurrentHashMap<>();

    /** Open browser connections that want EVERY stream (the multi-stream wall): one connection for all tiles. */
    private final List<SseEmitter> allStreams = new CopyOnWriteArrayList<>();

    /** Called when a browser opens the dashboard of a stream. */
    public SseEmitter subscribe(UUID streamId) {
        return open(subscribers.computeIfAbsent(streamId, id -> new CopyOnWriteArrayList<>()), streamId);
    }

    /**
     * Called when a browser opens the multi-stream wall. Browsers allow about 6 open connections per server,
     * so a wall of many streams must share ONE connection instead of one per stream.
     */
    public SseEmitter subscribeAll() {
        return open(allStreams, "all");
    }

    private SseEmitter open(List<SseEmitter> emitters, Object label) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitters.add(emitter);
        // Forget the connection when it ends, whatever the reason (tab closed, timeout, network error).
        Runnable remove = () -> emitters.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(error -> remove.run());
        try {
            // First event right away: the browser knows it is connected even if the chat is silent.
            emitter.send(SseEmitter.event().name("connected").data(label));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
        return emitter;
    }

    /** Called every 5 s for each scored window. */
    public void publish(HypeResult result) {
        send(subscribers.getOrDefault(result.streamId(), List.of()), result);
        send(allStreams, result);
    }

    private void send(List<SseEmitter> emitters, HypeResult result) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("hype").data(result)); // sent as JSON
            } catch (IOException | IllegalStateException e) {
                log.debug("Dropping a closed dashboard connection: {}", e.getMessage());
                emitter.completeWithError(e); // triggers onError → removed from the list
            }
        }
    }
}
