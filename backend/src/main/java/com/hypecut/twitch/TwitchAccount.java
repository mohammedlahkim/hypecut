package com.hypecut.twitch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * The Twitch account connected to HYPECUT (a single row, id = 1).
 * The tokens let HYPECUT create clips in the name of that account: they stay in the local database only.
 */
@Entity
@Table(name = "twitch_account")
public class TwitchAccount {

    static final short SINGLE_ID = 1;

    @Id
    private Short id;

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

    TwitchAccount(String userId, String login) {
        this.id = SINGLE_ID;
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
