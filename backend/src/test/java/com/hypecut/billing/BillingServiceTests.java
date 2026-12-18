package com.hypecut.billing;

import com.hypecut.account.AccountService;
import com.hypecut.account.MeResponse;
import com.hypecut.account.Plan;
import com.hypecut.account.UserAccountRepository;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.UnavailableException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BillingServiceTests {

    private static final UUID USER = UUID.randomUUID();
    private static final BillingProperties CONFIGURED = new BillingProperties("key", "1", "secret", "101", "103", "112",
            "https://hypeclutch.example", "https://api.lemonsqueezy.com");

    private final LemonSqueezyClient lemonSqueezy = mock(LemonSqueezyClient.class);
    private final AccountService accounts = mock(AccountService.class);

    @Test
    void checkoutOpensTheProvidersPageForThePlanAndComesBackToSettings() {
        when(accounts.me(USER)).thenReturn(me(false));
        when(lemonSqueezy.createCheckout(eq("103"), eq(USER), eq("me@example.com"), any()))
                .thenAnswer(call -> "https://pay.example/checkout?back=" + call.getArgument(3));

        String url = service(CONFIGURED).checkout(USER, Plan.QUARTERLY);

        assertThat(url).isEqualTo("https://pay.example/checkout?back=https://hypeclutch.example/app/settings?billing=success");
    }

    @Test
    void withoutPaymentKeysCheckoutSaysPaymentsAreNotSetUp() {
        BillingProperties empty = new BillingProperties("", "", "", "", "", "", "x", "x");

        assertThatThrownBy(() -> service(empty).checkout(USER, Plan.MONTHLY)).isInstanceOf(UnavailableException.class);
        assertThat(service(empty).plans()).allSatisfy(plan -> assertThat(plan.available()).isFalse());
        verifyNoInteractions(lemonSqueezy);
    }

    @Test
    void someoneWithAPlanCannotBuyASecondOne() {
        when(accounts.me(USER)).thenReturn(me(true));

        assertThatThrownBy(() -> service(CONFIGURED).checkout(USER, Plan.YEARLY)).isInstanceOf(ConflictException.class);
        verifyNoInteractions(lemonSqueezy);
    }

    private BillingService service(BillingProperties properties) {
        return new BillingService(properties, lemonSqueezy, accounts, mock(UserAccountRepository.class), JsonMapper.builder().build());
    }

    private static MeResponse me(boolean pro) {
        return new MeResponse(USER, "me@example.com", pro, null, null, null, null, 3, null);
    }
}
