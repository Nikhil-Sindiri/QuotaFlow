package com.quotaflow.core;

import java.math.BigDecimal;

/**
 * Per-item result.
 *
 * @param remainingInr    monthlyQuota - carriedOver - spentInMonth; negative when overspent
 * @param dailyQuotaInr   remaining / remainingDays for DYNAMIC (may be negative); zero for FIXED
 * @param carriedOverInr  overspend from earlier months deducted this month (zero unless penalised)
 * @param penalizedThisMonth this month's overspend is set to be deducted from next month
 * @param todayLeftInr    what is left of today's share after today's spending (DYNAMIC only)
 */
public record ItemQuota(
        BudgetItem item,
        BigDecimal spentInMonthInr,
        BigDecimal remainingInr,
        BigDecimal dailyQuotaInr,
        BigDecimal todayLeftInr,
        BigDecimal carriedOverInr,
        boolean penalizedThisMonth) {

    public ItemQuota(BudgetItem item, BigDecimal spentInMonthInr, BigDecimal remainingInr,
                     BigDecimal dailyQuotaInr, BigDecimal todayLeftInr) {
        this(item, spentInMonthInr, remainingInr, dailyQuotaInr, todayLeftInr, BigDecimal.ZERO, false);
    }


    public boolean isOverspent() {
        return remainingInr.signum() < 0;
    }
}
