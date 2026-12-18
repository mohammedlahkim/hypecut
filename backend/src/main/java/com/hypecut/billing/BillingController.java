package com.hypecut.billing;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.account.Plan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/billing")
@EnableConfigurationProperties(BillingProperties.class)
class BillingController {

    private final BillingService billing;

    BillingController(BillingService billing) {
        this.billing = billing;
    }

    /** Public: the pricing page shows them to visitors too. */
    @GetMapping("/plans")
    List<PlanResponse> plans() {
        return billing.plans();
    }

    record CheckoutRequest(@NotNull Plan plan) {
    }

    record CheckoutResponse(String url) {
    }

    /** POST /api/billing/checkout {"plan":"MONTHLY"} → {"url": "...lemonsqueezy.com/checkout/..."} */
    @PostMapping("/checkout")
    CheckoutResponse checkout(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody CheckoutRequest request) {
        return new CheckoutResponse(billing.checkout(me.id(), request.plan()));
    }

    /** Called by Lemon Squeezy, not by a browser. Raw bytes: the signature is computed over them exactly. */
    @PostMapping("/webhook")
    ResponseEntity<Void> webhook(@RequestBody byte[] body, @RequestHeader(name = "X-Signature", required = false) String signature) {
        billing.handleWebhook(body, signature);
        return ResponseEntity.ok().build();
    }
}
