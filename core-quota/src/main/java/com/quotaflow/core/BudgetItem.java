package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.Objects;

public record BudgetItem(String id, String name, BigDecimal monthlyQuotaInr, BudgetMode mode) {
    public BudgetItem {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(monthlyQuotaInr);
        Objects.requireNonNull(mode);
    }

    public BudgetItem withMode(BudgetMode newMode) {
        return new BudgetItem(id, name, monthlyQuotaInr, newMode);
    }

    public BudgetItem withMonthlyQuota(BigDecimal newQuota) {
        return new BudgetItem(id, name, newQuota, mode);
    }
}
