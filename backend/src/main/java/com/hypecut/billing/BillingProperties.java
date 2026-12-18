package com.hypecut.billing;

import com.hypecut.account.Plan;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Lemon Squeezy (the payment provider) settings, from .env. Empty = payments are off: the plans are shown
 * but "Choose this plan" answers that payments are not set up yet.
 */
@ConfigurationProperties("hypecut.billing")
public record BillingProperties(
        String apiKey,
        String storeId,
        String webhookSecret,
        String variantMonthly,
        String variantQuarterly,
        String variantYearly,
        @DefaultValue("http://localhost:4200") String frontendUrl,
        @DefaultValue("https://api.lemonsqueezy.com") String apiUrl
) {

    public boolean configured() {
        return present(apiKey) && present(storeId) && present(webhookSecret);
    }

    /** The Lemon Squeezy "variant" (product option) that sells this plan, or null. */
    public String variant(Plan plan) {
        String variant = switch (plan) {
            case MONTHLY -> variantMonthly;
            case QUARTERLY -> variantQuarterly;
            case YEARLY -> variantYearly;
        };
        return present(variant) ? variant.trim() : null;
    }

    /** The plan a variant sells, or null for a variant we do not know. */
    public Plan planOf(String variant) {
        if (variant == null) return null;
        for (Plan plan : Plan.values()) {
            if (variant.equals(variant(plan))) return plan;
        }
        return null;
    }

    private static boolean present(String value) {
        return value != null && !value.isBlank();
    }
}
