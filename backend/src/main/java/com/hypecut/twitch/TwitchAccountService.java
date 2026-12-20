package com.hypecut.twitch;

import com.hypecut.account.AccountDeletingEvent;
import com.hypecut.shared.error.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Connecting a Twitch account with OAuth 2 ("authorization code" flow), and keeping its token valid.
 * <ol>
 *   <li>{@link #startLogin}: we send the browser to Twitch with a random "state"</li>
 *   <li>the user accepts on twitch.tv; Twitch sends the browser back to us with a one-time "code"</li>
 *   <li>{@link #finishLogin}: we check the state (anti-CSRF) and trade the code for tokens, server to server</li>
 * </ol>
 * The access token lives ~4 hours; the refresh token gets a new one without asking the user again.
 */
@Service
public class TwitchAccountService {

    private static final Logger log = LoggerFactory.getLogger(TwitchAccountService.class);
    private static final Duration STATE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration REFRESH_MARGIN = Duration.ofMinutes(2);

    private final TwitchAccountRepository repository;
    private final TwitchApiClient api;
    private final TwitchProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    /** A login in progress: who started it, and when. */
    private record PendingLogin(UUID ownerId, Instant issued) {
    }

    /** state → login. In memory: a login started before a restart simply has to be redone. */
    private final Map<String, PendingLogin> pendingStates = new ConcurrentHashMap<>();

    @Autowired
    public TwitchAccountService(TwitchAccountRepository repository, TwitchApiClient api, TwitchProperties properties) {
        this(repository, api, properties, Clock.systemUTC());
    }

    TwitchAccountService(TwitchAccountRepository repository, TwitchApiClient api, TwitchProperties properties, Clock clock) {
        this.repository = repository;
        this.api = api;
        this.properties = properties;
        this.clock = clock;
    }

    public record Status(boolean configured, boolean connected, String login, boolean autoClip) {
    }

    @Transactional(readOnly = true)
    public Status status(UUID ownerId) {
        return repository.findById(ownerId)
                .map(account -> new Status(properties.configured(), true, account.getLogin(), account.isAutoClip()))
                .orElse(new Status(properties.configured(), false, null, false));
    }

    /** Step 1: the URL of Twitch's "authorize" page. */
    public String startLogin(UUID ownerId) {
        requireConfigured();
        Instant now = clock.instant();
        pendingStates.values().removeIf(login -> login.issued().plus(STATE_LIFETIME).isBefore(now)); // forget old ones
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        String state = HexFormat.of().formatHex(bytes);
        pendingStates.put(state, new PendingLogin(ownerId, now));
        return api.authorizeUrl(state);
    }

    /**
     * Step 3: Twitch came back with a code. The state says which HYPECLUTCH account started the login.
     * @return that account's id
     */
    @Transactional
    public UUID finishLogin(String code, String state) {
        requireConfigured();
        PendingLogin login = state == null ? null : pendingStates.remove(state); // usable once
        if (login == null || login.issued().plus(STATE_LIFETIME).isBefore(clock.instant())) {
            throw new BadRequestException("Twitch login expired or was not started here, try again");
        }
        TwitchApiClient.Tokens tokens = api.exchangeCode(code);
        TwitchApiClient.Validation who = api.validate(tokens.accessToken());
        if (who.scopes() == null || !who.scopes().contains(TwitchApiClient.SCOPE)) {
            throw new BadRequestException("Twitch did not grant the permission to create clips");
        }
        UUID ownerId = login.ownerId();
        TwitchAccount account = repository.findById(ownerId)
                .filter(existing -> existing.getUserId().equals(who.userId()))
                .orElseGet(() -> {
                    repository.deleteById(ownerId); // another Twitch account was connected: replace it
                    repository.flush();
                    return new TwitchAccount(ownerId, who.userId(), who.login());
                });
        account.updateTokens(tokens.accessToken(), tokens.refreshToken(), expiry(tokens));
        repository.save(account);
        log.info("Twitch account {} connected", who.login());
        return ownerId;
    }

    @Transactional
    public Status setAutoClip(UUID ownerId, boolean enabled) {
        TwitchAccount account = repository.findById(ownerId).orElseThrow(() -> new BadRequestException("Connect a Twitch account first"));
        account.setAutoClip(enabled);
        return status(ownerId);
    }

    @Transactional
    public Status disconnect(UUID ownerId) {
        repository.findById(ownerId).ifPresent(account -> {
            try {
                api.revoke(account.getAccessToken()); // tell Twitch to forget the token too
            } catch (RuntimeException e) {
                log.warn("Could not revoke the Twitch token: {}", e.getMessage());
            }
            repository.delete(account);
        });
        return status(ownerId);
    }

    @EventListener
    void onAccountDeleting(AccountDeletingEvent event) {
        disconnect(event.accountId());
    }

    /** True when highlights of live Twitch streams should be clipped automatically. */
    @Transactional(readOnly = true)
    public boolean autoClipEnabled(UUID ownerId) {
        return properties.configured() && ownerId != null && repository.findById(ownerId).map(TwitchAccount::isAutoClip).orElse(false);
    }

    /** True when a Twitch account is connected: it can clip on demand, even with the automatic clips off. */
    @Transactional(readOnly = true)
    public boolean canClip(UUID ownerId) {
        return properties.configured() && ownerId != null && repository.existsById(ownerId);
    }

    /** A valid access token, refreshed when it is (almost) expired. {@code force} = refresh even if it looks valid. */
    @Transactional(noRollbackFor = BadRequestException.class) // the delete below must stay deleted
    public synchronized String accessToken(UUID ownerId, boolean force) {
        TwitchAccount account = repository.findById(ownerId).orElseThrow(() -> new BadRequestException("No Twitch account connected"));
        if (!force && account.getExpiresAt().isAfter(clock.instant().plus(REFRESH_MARGIN))) {
            return account.getAccessToken();
        }
        try {
            TwitchApiClient.Tokens tokens = api.refresh(account.getRefreshToken());
            account.updateTokens(tokens.accessToken(), tokens.refreshToken(), expiry(tokens));
            repository.save(account);
            return tokens.accessToken();
        } catch (HttpClientErrorException e) {
            // refresh token revoked (password changed, app disconnected on twitch.tv...): the user must connect again
            repository.delete(account);
            throw new BadRequestException("The Twitch connection expired, connect your account again");
        }
    }

    private Instant expiry(TwitchApiClient.Tokens tokens) {
        return clock.instant().plusSeconds(tokens.expiresIn());
    }

    private void requireConfigured() {
        if (!properties.configured()) {
            throw new BadRequestException("Twitch clips are not configured: set TWITCH_CLIENT_ID and TWITCH_CLIENT_SECRET in .env");
        }
    }
}
