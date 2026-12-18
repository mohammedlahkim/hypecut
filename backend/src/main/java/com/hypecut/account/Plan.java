package com.hypecut.account;

import java.math.BigDecimal;

/** What HYPECLUTCH sells. Prices in US dollars; the payment provider charges them. */
public enum Plan {
    MONTHLY("Monthly", new BigDecimal("15.00"), "month", false),
    QUARTERLY("3 months", new BigDecimal("30.00"), "3 months", false),
    YEARLY("Yearly", new BigDecimal("89.99"), "year", true);

    private final String label;
    private final BigDecimal priceUsd;
    private final String period;
    private final boolean limitedOffer;

    Plan(String label, BigDecimal priceUsd, String period, boolean limitedOffer) {
        this.label = label;
        this.priceUsd = priceUsd;
        this.period = period;
        this.limitedOffer = limitedOffer;
    }

    public String label() {
        return label;
    }

    public BigDecimal priceUsd() {
        return priceUsd;
    }

    public String period() {
        return period;
    }

    public boolean limitedOffer() {
        return limitedOffer;
    }
}
