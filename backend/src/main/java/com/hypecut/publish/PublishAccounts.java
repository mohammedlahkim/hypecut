package com.hypecut.publish;

import com.hypecut.account.AccountDeletingEvent;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.UnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Connecting YouTube and TikTok accounts, and keeping their tokens fresh. */
@Service
class PublishAccounts {

    private static final Logger log = LoggerFactory.getLogger(PublishAccounts.class);
    private static final Duration LOGIN_LIFETIME = Duration.ofMinutes(10);
    private static final Duration REFRESH_MARGIN = Duration.ofMinutes(5);

    private final PublishAccountRepository repository;
    private final Map<PublishPlatform, Publisher> publishers = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    private record PendingLogin(UUID ownerId, PublishPlatform platform, Instant issued) {
    }

    /** state → login. In memory: a login started before a restart simply has to be redone. */
    private final Map<String, PendingLogin> pending = new ConcurrentHashMap<>();

    PublishAccounts(PublishAccountRepository repository, List<Publisher> publishers) {
        this.repository = repository;
        publishers.forEach(p -> this.publishers.put(p.platform(), p));
    }

    public record Status(PublishPlatform platform, boolean configured, boolean connected) {
    }

    List<Status> status(UUID ownerId) {
        List<PublishPlatform> connected = repository.findByOwnerId(ownerId).stream().map(PublishAccount::getPlatform).toList();
        return Arrays.stream(PublishPlatform.values())
                .map(p -> new Status(p, publisher(p).configured(), connected.contains(p))).toList();
    }

    String startLogin(UUID ownerId, PublishPlatform platform) {
        if (!publisher(platform).configured()) {
            throw new UnavailableException("Posting to this platform is not available yet");
        }
        Instant now = Instant.now();
        pending.values().removeIf(login -> login.issued().plus(LOGIN_LIFETIME).isBefore(now));
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        String state = HexFormat.of().formatHex(bytes);
        pending.put(state, new PendingLogin(ownerId, platform, now));
        return publisher(platform).authorizeUrl(state);
    }

    /** @param ownerId who is logged in on this browser: must be who started the login */
    void finishLogin(UUID ownerId, PublishPlatform platform, String code, String state) {
        PendingLogin login = state == null ? null : pending.remove(state); // usable once
        if (login == null || login.platform() != platform || !login.ownerId().equals(ownerId)
                || login.issued().plus(LOGIN_LIFETIME).isBefore(Instant.now())) {
            throw new BadRequestException("This connection expired or was not started here. Try again.");
        }
        Publisher.Tokens tokens = publisher(platform).exchangeCode(code);
        PublishAccount account = repository.findByOwnerIdAndPlatform(ownerId, platform)
                .orElseGet(() -> new PublishAccount(ownerId, platform));
        account.update(tokens, Instant.now());
        if (account.getRefreshToken() == null) {
            throw new BadRequestException("The platform did not allow posting later. Try to connect again.");
        }
        repository.saveAndFlush(account);
    }

    void disconnect(UUID ownerId, PublishPlatform platform) {
        repository.findByOwnerIdAndPlatform(ownerId, platform).ifPresent(this::forget);
    }

    /** One at a time: TikTok cancels the old refresh token, two refreshes together would lose the connection. */
    synchronized String accessToken(UUID ownerId, PublishPlatform platform) {
        PublishAccount account = repository.findByOwnerIdAndPlatform(ownerId, platform)
                .orElseThrow(() -> new Publisher.RefusedException("Connect your account first, in Settings."));
        if (account.getExpiresAt().isBefore(Instant.now().plus(REFRESH_MARGIN))) {
            try {
                account.update(publisher(platform).refresh(account.getRefreshToken()), Instant.now());
            } catch (HttpClientErrorException.BadRequest | HttpClientErrorException.Unauthorized | Publisher.RefusedException e) {
                repository.delete(account); // the user took the permission back, or it expired
                throw new Publisher.RefusedException("The connection expired. Connect your account again in Settings.");
            }
            repository.saveAndFlush(account);
        }
        return account.tokens().accessToken();
    }

    Publisher publisher(PublishPlatform platform) {
        return publishers.get(platform);
    }

    @EventListener
    void onAccountDeleting(AccountDeletingEvent event) {
        repository.findByOwnerId(event.accountId()).forEach(this::forget);
    }

    private void forget(PublishAccount account) {
        try {
            publisher(account.getPlatform()).revoke(account.tokens()); // tell the platform to forget it too
        } catch (RuntimeException e) {
            log.warn("Could not revoke a {} connection: {}", account.getPlatform(), e.getClass().getSimpleName());
        }
        repository.delete(account);
    }
}
