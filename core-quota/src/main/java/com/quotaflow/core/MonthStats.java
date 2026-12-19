package com.quotaflow.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param avgDailySpendInr   total spent / days elapsed this month (including today)
 * @param projectedSpendInr  avgDailySpend extrapolated to the whole month
 * @param dynamicBudgetInr   sum of quotas of DYNAMIC items
 * @param dynamicSpentInr    spending recorded against DYNAMIC items
 * @param projectedDynamicOverInr positive when the dynamic projection exceeds the dynamic budget
 * @param byItem             items with spending, largest first
 * @param last7Days          oldest first, ending today, zero-filled
 * @param busiestDay         day with the highest spend this month, or null if nothing spent
 */
public record MonthStats(
        BigDecimal totalSpentInr,
        int expenseCount,
        BigDecimal avgDailySpendInr,
        BigDecimal projectedSpendInr,
        BigDecimal dynamicBudgetInr,
        BigDecimal dynamicSpentInr,
        BigDecimal projectedDynamicOverInr,
        List<ItemSpend> byItem,
        List<DaySpend> last7Days,
        DaySpend busiestDay) {

    /** @param sharePercent share of total month spending, 0-100 */
    public record ItemSpend(BudgetItem item, BigDecimal spentInr, int sharePercent) {
    }

    public record DaySpend(LocalDate date, BigDecimal spentInr) {
    }
}
