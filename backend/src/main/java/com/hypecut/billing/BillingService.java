package com.hypecut.billing;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.hypecut.account.AccountService;
import com.hypecut.account.MeResponse;
import com.hypecut.account.Plan;
import com.hypecut.account.UserAccountRepository;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.UnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Plans, checkout, and the payment provider's webhook that keeps each account's subscription up to date. */
@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);

    private final BillingProperties properties;
    private final LemonSqueezyClient lemonSqueezy;
    private final AccountService accounts;
    private final UserAccountRepository users;
    private final JsonMapper json;

    BillingService(BillingProperties properties, LemonSqueezyClient lemonSqueezy, AccountService accounts,
                   UserAccountRepository users, JsonMapper json) {
        this.properties = properties;
        this.lemonSqueezy = lemonSqueezy;
        this.accounts = accounts;
        this.users = users;
        this.json = json;
    }

    public List<PlanResponse> plans() {
        return Arrays.stream(Plan.values())
                .map(plan -> PlanResponse.of(plan, properties.configured() && properties.variant(plan) != null))
                .toList();
    }

    /** @return the checkout page to send the browser to */
    public String checkout(UUID userId, Plan plan) {
        String variant = properties.configured() ? properties.variant(plan) : null;
        if (variant == null) {
            throw new UnavailableException("Payments are not set up yet on this HYPECLUTCH server.");
        }
        MeResponse me = accounts.me(userId);
        if (me.pro()) {
            throw new ConflictException("You already have a plan. Change it from Settings → Manage subscription.");
        }
        return lemonSqueezy.createCheckout(variant, userId, me.email(), properties.frontendUrl() + "/app/settings?billing=success");
    }

    /**
     * POST /api/billing/webhook. The body is checked against the X-Signature header (HMAC-SHA256 with the
     * webhook secret) before anything in it is believed.
     */
    public void handleWebhook(byte[] body, String signature) {
        if (!properties.configured()) {
            throw new UnavailableException("Payments are not set up");
        }
        if (!validSignature(body, signature)) {
            throw new BadRequestException("Invalid signature");
        }
        JsonNode event;
        try {
            event = json.readTree(body);
        } catch (tools.jackson.core.JacksonException e) {
            throw new BadRequestException("Invalid JSON");
        }
        String name = event.path("meta").path("event_name").asString();
        JsonNode data = event.path("data");
        if (!name.startsWith("subscription_") || !"subscriptions".equals(data.path("type").asString())) {
            log.debug("Ignoring billing event {}", name);
            return;
        }
        String subscriptionId = data.path("id").asString();
        Optional<UUID> owner = userId(event.path("meta").path("custom_data").path("user_id").asString(null))
                .or(() -> users.findBySubscriptionId(subscriptionId).map(user -> user.getId()));
        if (owner.isEmpty()) {
            log.warn("Billing event {} for subscription {} matches no account", name, subscriptionId);
            return;
        }
        JsonNode attributes = data.path("attributes");
        accounts.applySubscription(owner.get(),
                properties.planOf(attributes.path("variant_id").asString(null)),
                subscriptionId,
                attributes.path("status").asString(null),
                instant(attributes.path("renews_at")),
                instant(attributes.path("ends_at")),
                text(attributes.path("urls").path("customer_portal")));
        log.info("Subscription {} of account {} is now {} ({})", subscriptionId, owner.get(), attributes.path("status").asString(), name);
    }

    private boolean validSignature(byte[] body, String signature) {
        if (signature == null || signature.isBlank()) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.webhookSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = HexFormat.of().formatHex(mac.doFinal(body)).getBytes(StandardCharsets.UTF_8);
            // constant time: the comparison must not tell an attacker how many characters were right
            return MessageDigest.isEqual(expected, signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Optional<UUID> userId(String value) {
        try {
            return value == null ? Optional.empty() : Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static Instant instant(JsonNode node) {
        String value = text(node);
        return value == null ? null : Instant.parse(value);
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() || node.asString().isBlank() ? null : node.asString();
    }
}
