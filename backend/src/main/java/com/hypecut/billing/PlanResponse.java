package com.hypecut.billing;

import com.hypecut.account.Plan;

import java.math.BigDecimal;

public record PlanResponse(Plan id, String label, BigDecimal priceUsd, String period, boolean limitedOffer, boolean available) {

    static PlanResponse of(Plan plan, boolean available) {
        return new PlanResponse(plan, plan.label(), plan.priceUsd(), plan.period(), plan.limitedOffer(), available);
    }
}
