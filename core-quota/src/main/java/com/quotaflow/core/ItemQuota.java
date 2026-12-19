package com.quotaflow.core;

import java.math.BigDecimal;

/**
 * Per-item result.
 *
 * @param remainingInr    monthlyQuota - spentInMonth; negative when overspent
 * @param dailyQuotaInr   remaining / remainingDays for DYNAMIC (may be negative); zero for FIXED
 * @param todayLeftInr    what is left of today's share after today's spending (DYNAMIC only)
 */
public record ItemQuota(
        BudgetItem item,
        BigDecimal spentInMonthInr,
        BigDecimal remainingInr,
        BigDecimal dailyQuotaInr,
        BigDecimal todayLeftInr) {

    public boolean isOverspent() {
        return remainingInr.signum() < 0;
    }
}
