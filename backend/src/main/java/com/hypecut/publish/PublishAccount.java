package com.hypecut.publish;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** A YouTube or TikTok account connected to a HYPECLUTCH account. The tokens never leave the server. */
@Entity
@Table(name = "publish_accounts")
class PublishAccount {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private PublishPlatform platform;

    @Column(name = "access_token", nullable = false, columnDefinition = "text")
    private String accessToken;

    @Column(name = "refresh_token", nullable = false, columnDefinition = "text")
    private String refreshToken;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected PublishAccount() {
    }

    PublishAccount(UUID ownerId, PublishPlatform platform) {
        this.ownerId = ownerId;
        this.platform = platform;
    }

    void update(Publisher.Tokens tokens, Instant now) {
        accessToken = tokens.accessToken();
        if (tokens.refreshToken() != null) { // Google only sends it the first time
            refreshToken = tokens.refreshToken();
        }
        expiresAt = now.plusSeconds(tokens.expiresIn());
    }

    Publisher.Tokens tokens() {
        return new Publisher.Tokens(accessToken, refreshToken, 0, null);
    }

    PublishPlatform getPlatform() {
        return platform;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    String getRefreshToken() {
        return refreshToken;
    }
}
