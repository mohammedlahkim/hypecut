package com.hypecut.account;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing: after {@link #MAX_FAILURES} wrong passwords for an email within
 * {@link #WINDOW}, that email cannot log in until the oldest failure is older than the window.
 * In memory: a restart forgets the counters, which is fine for this purpose.
 */
@Component
class LoginAttempts {

    static final int MAX_FAILURES = 10;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    LoginAttempts() {
        this(Clock.systemUTC());
    }

    LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    boolean blocked(String email) {
        return count(email) >= MAX_FAILURES;
    }

    /** How many were noted in the last {@link #WINDOW}. */
    int count(String key) {
        Deque<Instant> recent = failures.get(key);
        if (recent == null) return 0;
        synchronized (recent) {
            forgetOld(recent);
            return recent.size();
        }
    }

    void failed(String email) {
        Deque<Instant> recent = failures.computeIfAbsent(email, e -> new ArrayDeque<>());
        synchronized (recent) {
            forgetOld(recent);
            recent.addLast(clock.instant());
        }
    }

    void succeeded(String email) {
        failures.remove(email);
    }

    private void forgetOld(Deque<Instant> recent) {
        Instant limit = clock.instant().minus(WINDOW);
        while (!recent.isEmpty() && recent.peekFirst().isBefore(limit)) {
            recent.removeFirst();
        }
    }
}
