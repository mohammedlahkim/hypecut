package com.hypecut.twitch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * The Twitch account a HYPECLUTCH account connected (at most one per HYPECLUTCH account).
 * The tokens let HYPECLUTCH create clips in the name of that Twitch account: they never leave the server.
 */
@Entity
@Table(name = "twitch_accounts")
public class TwitchAccount {

    /** The HYPECLUTCH account (users.id) this connection belongs to. */
    @Id
    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private String login;

    @Column(name = "access_token", nullable = false)
    private String accessToken;

    @Column(name = "refresh_token", nullable = false)
    private String refreshToken;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "auto_clip", nullable = false)
    private boolean autoClip = true;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TwitchAccount() {
    }

    TwitchAccount(UUID ownerId, String userId, String login) {
        this.ownerId = ownerId;
        this.userId = userId;
        this.login = login;
    }

    void updateTokens(String accessToken, String refreshToken, Instant expiresAt) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.expiresAt = expiresAt;
    }

    void setAutoClip(boolean autoClip) {
        this.autoClip = autoClip;
    }

    UUID getOwnerId() {
        return ownerId;
    }

    String getUserId() {
        return userId;
    }

    String getLogin() {
        return login;
    }

    String getAccessToken() {
        return accessToken;
    }

    String getRefreshToken() {
        return refreshToken;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    boolean isAutoClip() {
        return autoClip;
    }
}
