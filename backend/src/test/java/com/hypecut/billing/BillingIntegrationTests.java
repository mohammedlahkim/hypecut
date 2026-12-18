package com.hypecut.billing;

import com.hypecut.TestcontainersConfiguration;
import com.hypecut.account.AccountPrincipal;
import com.hypecut.account.AccountService;
import com.hypecut.account.Plan;
import com.hypecut.shared.error.PaymentRequiredException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The plans, the free tries, and the payment provider's webhook turning Pro on and off. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
        "hypecut.billing.api-key=test-key",
        "hypecut.billing.store-id=1",
        "hypecut.billing.webhook-secret=" + BillingIntegrationTests.SECRET,
        "hypecut.billing.variant-monthly=101",
        "hypecut.billing.variant-quarterly=103",
        "hypecut.billing.variant-yearly=112"})
class BillingIntegrationTests {

    static final String SECRET = "webhook-secret-for-tests";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accounts;

    @Test
    void thePlansAreMonthlyQuarterlyAndAYearlyLimitedOffer() {
        var plans = assertThat(mvc.get().uri("/api/billing/plans")).hasStatusOk().bodyJson();
        plans.extractingPath("$[*].id").asArray().containsExactly("MONTHLY", "QUARTERLY", "YEARLY");
        plans.extractingPath("$[*].priceUsd").asArray().containsExactly(15.00, 30.00, 89.99);
        plans.extractingPath("$[*].limitedOffer").asArray().containsExactly(false, false, true);
        plans.extractingPath("$[*].available").asArray().containsOnly(true);
    }

    @Test
    void threeFreeTriesThenAPlanIsNeeded() {
        UUID id = newAccount().id();
        accounts.useTry(id);
        accounts.useTry(id);
        accounts.useTry(id);

        assertThat(accounts.me(id).freeTriesLeft()).isZero();
        assertThatThrownBy(() -> accounts.useTry(id)).isInstanceOf(PaymentRequiredException.class);
    }

    @Test
    void aPaidSubscriptionMakesTheAccountProUntilItExpires() {
        UUID id = newAccount().id();
        Instant renews = Instant.now().plus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

        assertThat(webhook(event("subscription_created", id, "active", "101", renews, null))).hasStatusOk();
        var me = accounts.me(id);
        assertThat(me.pro()).isTrue();
        assertThat(me.plan()).isEqualTo(Plan.MONTHLY);
        assertThat(me.renewsAt()).isEqualTo(renews);
        assertThat(me.manageUrl()).isEqualTo("https://shop.example/billing");

        // with a plan, watching chats costs no try
        accounts.useTry(id);
        accounts.useTry(id);
        accounts.useTry(id);
        accounts.useTry(id);
        assertThat(accounts.me(id).freeTriesLeft()).isEqualTo(3);

        assertThat(webhook(event("subscription_expired", id, "expired", "101", null, Instant.now()))).hasStatusOk();
        assertThat(accounts.me(id).pro()).isFalse();
    }

    @Test
    void aCancelledSubscriptionStaysProUntilTheEndOfThePaidPeriod() {
        UUID id = newAccount().id();
        Instant ends = Instant.now().plus(10, ChronoUnit.DAYS);

        webhook(event("subscription_cancelled", id, "cancelled", "112", null, ends));

        assertThat(accounts.me(id).pro()).isTrue();
        assertThat(accounts.me(id).plan()).isEqualTo(Plan.YEARLY);
    }

    @Test
    void aWebhookWithAWrongSignatureChangesNothing() {
        UUID id = newAccount().id();
        String body = event("subscription_created", id, "active", "101", null, null);

        assertThat(mvc.post().uri("/api/billing/webhook").contentType(MediaType.APPLICATION_JSON)
                .header("X-Signature", "0".repeat(64)).content(body)).hasStatus(400);
        assertThat(mvc.post().uri("/api/billing/webhook").contentType(MediaType.APPLICATION_JSON).content(body))
                .hasStatus(400);
        assertThat(accounts.me(id).pro()).isFalse();
    }

    private AccountPrincipal newAccount() {
        return accounts.signup("buyer-" + UUID.randomUUID() + "@example.com", "buyer password");
    }

    private org.springframework.test.web.servlet.assertj.MvcTestResult webhook(String body) {
        return mvc.post().uri("/api/billing/webhook").contentType(MediaType.APPLICATION_JSON)
                .header("X-Signature", sign(body)).content(body).exchange();
    }

    /** The shape Lemon Squeezy sends: meta (event, our custom data) + the subscription object. */
    private static String event(String name, UUID userId, String status, String variant, Instant renewsAt, Instant endsAt) {
        return """
                {"meta":{"event_name":"%s","custom_data":{"user_id":"%s"}},
                 "data":{"type":"subscriptions","id":"sub_%s","attributes":{
                   "status":"%s","variant_id":%s,"renews_at":%s,"ends_at":%s,
                   "urls":{"customer_portal":"https://shop.example/billing"}}}}
                """.formatted(name, userId, userId.toString().substring(0, 8), status, variant,
                renewsAt == null ? "null" : "\"" + renewsAt + "\"", endsAt == null ? "null" : "\"" + endsAt + "\"");
    }

    private static String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
