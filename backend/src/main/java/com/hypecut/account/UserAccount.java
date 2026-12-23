package com.hypecut.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** A HYPECLUTCH account: who logs in, how many free tries are left, and the subscription if there is one. */
@Entity
@Table(name = "users")
public class UserAccount {

    /** Everyone can watch this many streams' chats before needing a plan. */
    public static final int FREE_TRIES = 15;

    /** Subscription states (as the payment provider names them) that give Pro. */
    private static final Set<String> PAID_STATUSES = Set.of("active", "on_trial", "past_due");

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "free_tries_used", nullable = false)
    private int freeTriesUsed;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Plan plan;

    @Column(name = "subscription_id", length = 50)
    private String subscriptionId;

    @Column(name = "subscription_status", length = 20)
    private String subscriptionStatus;

    @Column(name = "subscription_renews_at")
    private Instant subscriptionRenewsAt;

    @Column(name = "subscription_ends_at")
    private Instant subscriptionEndsAt;

    @Column(name = "manage_url", length = 500)
    private String manageUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserAccount() {
    }

    public UserAccount(String email, String passwordHash) {
        this.email = normalize(email);
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    /** Emails are compared lowercase: Bob@x.com and bob@x.com are the same account. */
    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Pro = a subscription that is paid (or in its grace period), or cancelled but not over yet.
     */
    public boolean isPro(Instant now) {
        if (subscriptionStatus == null) return false;
        if (PAID_STATUSES.contains(subscriptionStatus)) return true;
        return "cancelled".equals(subscriptionStatus) && subscriptionEndsAt != null && subscriptionEndsAt.isAfter(now);
    }

    public int freeTriesLeft() {
        return Math.max(0, FREE_TRIES - freeTriesUsed);
    }

    /** @return false when no try is left */
    boolean useFreeTry() {
        if (freeTriesLeft() == 0) return false;
        freeTriesUsed++;
        return true;
    }

    void applySubscription(Plan plan, String subscriptionId, String status, Instant renewsAt, Instant endsAt, String manageUrl) {
        if (plan != null) this.plan = plan;
        this.subscriptionId = subscriptionId;
        this.subscriptionStatus = status;
        this.subscriptionRenewsAt = renewsAt;
        this.subscriptionEndsAt = endsAt;
        if (manageUrl != null) this.manageUrl = manageUrl;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    void changePassword(String newHash) {
        this.passwordHash = Objects.requireNonNull(newHash, "newHash");
    }

    String getPasswordHash() {
        return passwordHash;
    }

    public Plan getPlan() {
        return plan;
    }

    public String getSubscriptionStatus() {
        return subscriptionStatus;
    }

    public Instant getSubscriptionRenewsAt() {
        return subscriptionRenewsAt;
    }

    public Instant getSubscriptionEndsAt() {
        return subscriptionEndsAt;
    }

    public String getManageUrl() {
        return manageUrl;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserAccount other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return UserAccount.class.hashCode();
    }
}
