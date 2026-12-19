package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * @param penalizeOverspend when true (DYNAMIC only), whatever was overspent in earlier months
 *                          is deducted from this item's budget in the current month
 */
public record BudgetItem(String id, String name, BigDecimal monthlyQuotaInr, BudgetMode mode,
                         boolean penalizeOverspend) {
    public BudgetItem {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(monthlyQuotaInr);
        Objects.requireNonNull(mode);
    }

    public BudgetItem(String id, String name, BigDecimal monthlyQuotaInr, BudgetMode mode) {
        this(id, name, monthlyQuotaInr, mode, false);
    }

    public BudgetItem withMode(BudgetMode newMode) {
        return new BudgetItem(id, name, monthlyQuotaInr, newMode, penalizeOverspend);
    }

    public BudgetItem withMonthlyQuota(BigDecimal newQuota) {
        return new BudgetItem(id, name, newQuota, mode, penalizeOverspend);
    }

    public BudgetItem withPenalizeOverspend(boolean penalize) {
        return new BudgetItem(id, name, monthlyQuotaInr, mode, penalize);
    }
}
