package com.quotaflow.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Pure, stateless quota math. Spending is always scoped to the month of {@code today}. */
public final class QuotaCalculator {
    private static final int SCALE = 2;

    private QuotaCalculator() {
    }

    /** Days left in the month including today; always in [1, 31]. */
    public static int remainingDays(LocalDate today) {
        int days = YearMonth.from(today).lengthOfMonth() - today.getDayOfMonth() + 1;
        return Math.max(1, days);
    }

    public static MonthSummary summarize(BigDecimal incomeInr, List<BudgetItem> items,
                                         List<Expense> expenses, LocalDate today) {
        return summarize(incomeInr, items, expenses, today, java.util.Set.of());
    }

    /** {@code expenses} may span several months; {@code penalties} lists overspends to roll into the next month. */
    public static MonthSummary summarize(BigDecimal incomeInr, List<BudgetItem> items,
                                         List<Expense> expenses, LocalDate today,
                                         java.util.Set<Penalty> penalties) {
        YearMonth month = YearMonth.from(today);
        int days = remainingDays(today);
        BigDecimal daysBd = BigDecimal.valueOf(days);

        List<ItemQuota> results = new ArrayList<>(items.size());
        BigDecimal allocated = BigDecimal.ZERO;
        BigDecimal dailyTotal = BigDecimal.ZERO;
        BigDecimal todayLeftTotal = BigDecimal.ZERO;

        for (BudgetItem item : items) {
            BigDecimal spent = BigDecimal.ZERO;
            BigDecimal spentToday = BigDecimal.ZERO;
            for (Expense e : expenses) {
                if (e.itemId().equals(item.id()) && YearMonth.from(e.date()).equals(month)) {
                    spent = spent.add(e.amountInr());
                    if (e.date().equals(today)) {
                        spentToday = spentToday.add(e.amountInr());
                    }
                }
            }
            BigDecimal carried = item.mode() == BudgetMode.DYNAMIC
                    ? carriedOverspend(item, expenses, penalties, month) : BigDecimal.ZERO;
            BigDecimal remaining = item.monthlyQuotaInr().subtract(carried).subtract(spent);
            BigDecimal daily = BigDecimal.ZERO;
            BigDecimal todayLeft = BigDecimal.ZERO;
            if (item.mode() == BudgetMode.DYNAMIC) {
                daily = remaining.divide(daysBd, SCALE, RoundingMode.HALF_EVEN);
                // Today's share as it stood before today's spending, minus what was spent today.
                BigDecimal remainingAtDayStart = remaining.add(spentToday);
                todayLeft = remainingAtDayStart.divide(daysBd, SCALE, RoundingMode.HALF_EVEN)
                        .subtract(spentToday);
            }
            allocated = allocated.add(item.monthlyQuotaInr());
            dailyTotal = dailyTotal.add(daily);
            todayLeftTotal = todayLeftTotal.add(todayLeft);
            results.add(new ItemQuota(item, spent, remaining, daily, todayLeft, carried,
                    penalties.contains(new Penalty(item.id(), month))));
        }
        return new MonthSummary(days, incomeInr, incomeInr.subtract(allocated),
                dailyTotal, todayLeftTotal, List.copyOf(results));
    }

    /**
     * Overspend carried into {@code month}: for each earlier month the user penalised, whatever
     * was spent beyond the quota (plus any overspend carried into that month) moves to the next one.
     */
    static BigDecimal carriedOverspend(BudgetItem item, List<Expense> expenses,
                                       java.util.Set<Penalty> penalties, YearMonth month) {
        java.util.TreeMap<YearMonth, BigDecimal> byMonth = new java.util.TreeMap<>();
        for (Expense e : expenses) {
            YearMonth m = YearMonth.from(e.date());
            if (e.itemId().equals(item.id()) && m.isBefore(month)) {
                byMonth.merge(m, e.amountInr(), BigDecimal::add);
            }
        }
        BigDecimal carry = BigDecimal.ZERO;
        YearMonth cursor = byMonth.isEmpty() ? month : byMonth.firstKey();
        while (cursor.isBefore(month)) {
            BigDecimal over = byMonth.getOrDefault(cursor, BigDecimal.ZERO)
                    .add(carry).subtract(item.monthlyQuotaInr()).max(BigDecimal.ZERO);
            carry = penalties.contains(new Penalty(item.id(), cursor)) ? over : BigDecimal.ZERO;
            cursor = cursor.plusMonths(1);
        }
        return carry;
    }
}
