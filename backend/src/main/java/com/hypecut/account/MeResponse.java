package com.hypecut.account;

import java.time.Instant;
import java.util.UUID;

/** GET /api/auth/me: who is logged in and what they may use. Never contains the password hash. */
public record MeResponse(UUID id, String email, boolean pro, Plan plan, String subscriptionStatus,
                         Instant renewsAt, Instant endsAt, int freeTriesLeft, String manageUrl) {

    static MeResponse from(UserAccount account, Instant now) {
        return new MeResponse(account.getId(), account.getEmail(), account.isPro(now), account.getPlan(),
                account.getSubscriptionStatus(), account.getSubscriptionRenewsAt(), account.getSubscriptionEndsAt(),
                account.freeTriesLeft(), account.getManageUrl());
    }
}
