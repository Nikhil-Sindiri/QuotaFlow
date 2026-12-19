package com.quotaflow.core;

import com.quotaflow.core.MonthStats.DaySpend;
import com.quotaflow.core.MonthStats.ItemSpend;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Spending statistics for the month containing {@code today}; expenses of other months are ignored. */
public final class StatsCalculator {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private StatsCalculator() {
    }

    public static MonthStats compute(List<BudgetItem> items, List<Expense> expenses, LocalDate today) {
        YearMonth month = YearMonth.from(today);
        Map<String, BudgetItem> byId = new LinkedHashMap<>();
        for (BudgetItem item : items) {
            byId.put(item.id(), item);
        }

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal dynamicSpent = BigDecimal.ZERO;
        int count = 0;
        Map<String, BigDecimal> perItem = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> perDay = new TreeMap<>();

        for (Expense e : expenses) {
            if (!YearMonth.from(e.date()).equals(month)) {
                continue;
            }
            count++;
            total = total.add(e.amountInr());
            perItem.merge(e.itemId(), e.amountInr(), BigDecimal::add);
            perDay.merge(e.date(), e.amountInr(), BigDecimal::add);
            BudgetItem item = byId.get(e.itemId());
            if (item != null && item.mode() == BudgetMode.DYNAMIC) {
                dynamicSpent = dynamicSpent.add(e.amountInr());
            }
        }

        BigDecimal dynamicBudget = BigDecimal.ZERO;
        for (BudgetItem item : items) {
            if (item.mode() == BudgetMode.DYNAMIC) {
                dynamicBudget = dynamicBudget.add(item.monthlyQuotaInr());
            }
        }

        BigDecimal daysElapsed = BigDecimal.valueOf(today.getDayOfMonth());
        BigDecimal avg = total.divide(daysElapsed, 2, RoundingMode.HALF_EVEN);
        BigDecimal projected = total.multiply(BigDecimal.valueOf(month.lengthOfMonth()))
                .divide(daysElapsed, 2, RoundingMode.HALF_EVEN);
        BigDecimal projectedDynamic = dynamicSpent.multiply(BigDecimal.valueOf(month.lengthOfMonth()))
                .divide(daysElapsed, 2, RoundingMode.HALF_EVEN);

        List<ItemSpend> ranked = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : perItem.entrySet()) {
            BudgetItem item = byId.getOrDefault(e.getKey(),
                    new BudgetItem(e.getKey(), e.getKey(), BigDecimal.ZERO, BudgetMode.DYNAMIC));
            int share = total.signum() == 0 ? 0
                    : e.getValue().multiply(HUNDRED).divide(total, 0, RoundingMode.HALF_UP).intValue();
            ranked.add(new ItemSpend(item, e.getValue(), share));
        }
        ranked.sort(Comparator.comparing(ItemSpend::spentInr).reversed());

        List<DaySpend> week = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            // Days before the 1st belong to the previous month, which is excluded from this month's stats.
            BigDecimal spent = YearMonth.from(d).equals(month) ? perDay.getOrDefault(d, BigDecimal.ZERO)
                    : BigDecimal.ZERO;
            week.add(new DaySpend(d, spent));
        }

        DaySpend busiest = null;
        for (Map.Entry<LocalDate, BigDecimal> e : perDay.entrySet()) {
            if (busiest == null || e.getValue().compareTo(busiest.spentInr()) > 0) {
                busiest = new DaySpend(e.getKey(), e.getValue());
            }
        }

        return new MonthStats(total, count, avg, projected, dynamicBudget, dynamicSpent,
                projectedDynamic.subtract(dynamicBudget), List.copyOf(ranked), List.copyOf(week), busiest);
    }
}
