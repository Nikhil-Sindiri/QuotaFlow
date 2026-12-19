package com.quotaflow.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param avgDailySpendInr   total spent / days elapsed this month (including today)
 * @param dynamicBudgetInr   sum of quotas of DYNAMIC items
 * @param dynamicSpentInr    spending recorded against DYNAMIC items
 * @param byItem             items with spending, largest first
 * @param dailyDynamic       spend on DYNAMIC items for each day from the 1st to today, zero-filled
 * @param dailyQuotaInr      dynamicBudget / days in the month: the even daily allowance
 * @param busiestDay         day with the highest spend this month, or null if nothing spent
 */
public record MonthStats(
        BigDecimal totalSpentInr,
        int expenseCount,
        BigDecimal avgDailySpendInr,
        BigDecimal dynamicBudgetInr,
        BigDecimal dynamicSpentInr,
        List<ItemSpend> byItem,
        List<DaySpend> dailyDynamic,
        BigDecimal dailyQuotaInr,
        DaySpend busiestDay) {

    /**
     * @param sharePercent     share of total month spending, 0-100
     * @param previousSpentInr what the item cost in the previous month (zero if none)
     */
    public record ItemSpend(BudgetItem item, BigDecimal spentInr, int sharePercent, BigDecimal previousSpentInr) {
    }

    /**
     * @param monthsOverspent   months in which spend went beyond the item's monthly quota
     * @param totalOverspentInr sum of those overspends
     * @param monthsPenalised   overspent months the user chose to penalise
     */
    public record ItemOverspend(BudgetItem item, int monthsOverspent, BigDecimal totalOverspentInr,
                                int monthsPenalised) {
    }

    public record DaySpend(LocalDate date, BigDecimal spentInr, java.util.Map<String, BigDecimal> byItem) {
        public DaySpend(LocalDate date, BigDecimal spentInr) {
            this(date, spentInr, java.util.Map.of());
        }
    }
}
