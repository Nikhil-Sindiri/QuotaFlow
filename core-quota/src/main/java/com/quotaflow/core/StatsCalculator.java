package com.quotaflow.core;

import com.quotaflow.core.MonthStats.DaySpend;
import com.quotaflow.core.MonthStats.ItemOverspend;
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

/** Spending statistics for the month containing {@code today}; other months only feed the previous-month comparison. */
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
        Map<LocalDate, BigDecimal> perDayDynamic = new TreeMap<>();
        Map<LocalDate, Map<String, BigDecimal>> perDayItem = new TreeMap<>();
        Map<String, BigDecimal> previousPerItem = new LinkedHashMap<>();

        for (Expense e : expenses) {
            if (YearMonth.from(e.date()).equals(month.minusMonths(1))) {
                previousPerItem.merge(e.itemId(), e.amountInr(), BigDecimal::add);
            }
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
                perDayDynamic.merge(e.date(), e.amountInr(), BigDecimal::add);
                perDayItem.computeIfAbsent(e.date(), k -> new LinkedHashMap<>())
                        .merge(e.itemId(), e.amountInr(), BigDecimal::add);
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

        List<ItemSpend> ranked = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : perItem.entrySet()) {
            BudgetItem item = byId.getOrDefault(e.getKey(),
                    new BudgetItem(e.getKey(), e.getKey(), BigDecimal.ZERO, BudgetMode.DYNAMIC));
            int share = total.signum() == 0 ? 0
                    : e.getValue().multiply(HUNDRED).divide(total, 0, RoundingMode.HALF_UP).intValue();
            ranked.add(new ItemSpend(item, e.getValue(), share,
                    previousPerItem.getOrDefault(e.getKey(), BigDecimal.ZERO)));
        }
        ranked.sort(Comparator.comparing(ItemSpend::spentInr).reversed());

        List<DaySpend> daily = new ArrayList<>();
        for (int day = 1; day <= today.getDayOfMonth(); day++) {
            LocalDate d = month.atDay(day);
            daily.add(new DaySpend(d, perDayDynamic.getOrDefault(d, BigDecimal.ZERO),
                    perDayItem.getOrDefault(d, Map.of())));
        }
        BigDecimal dailyQuota = dynamicBudget.divide(BigDecimal.valueOf(month.lengthOfMonth()), 2, RoundingMode.HALF_EVEN);

        DaySpend busiest = null;
        for (Map.Entry<LocalDate, BigDecimal> e : perDay.entrySet()) {
            if (busiest == null || e.getValue().compareTo(busiest.spentInr()) > 0) {
                busiest = new DaySpend(e.getKey(), e.getValue());
            }
        }

        return new MonthStats(total, count, avg, dynamicBudget, dynamicSpent,
                List.copyOf(ranked), List.copyOf(daily), dailyQuota, busiest);
    }

    /**
     * Which DYNAMIC items went over their monthly quota, counted over every month up to and including
     * {@code upTo}. The most frequently overspent items come first.
     */
    public static List<ItemOverspend> overspendReport(List<BudgetItem> items, List<Expense> expenses,
                                                      java.util.Set<Penalty> penalties, YearMonth upTo) {
        Map<String, Map<YearMonth, BigDecimal>> spent = new LinkedHashMap<>();
        for (Expense e : expenses) {
            YearMonth m = YearMonth.from(e.date());
            if (!m.isAfter(upTo)) {
                spent.computeIfAbsent(e.itemId(), k -> new TreeMap<>()).merge(m, e.amountInr(), BigDecimal::add);
            }
        }
        List<ItemOverspend> report = new ArrayList<>();
        for (BudgetItem item : items) {
            if (item.mode() != BudgetMode.DYNAMIC) {
                continue;
            }
            int months = 0;
            int penalised = 0;
            BigDecimal total = BigDecimal.ZERO;
            for (Map.Entry<YearMonth, BigDecimal> e : spent.getOrDefault(item.id(), Map.of()).entrySet()) {
                BigDecimal over = e.getValue().subtract(item.monthlyQuotaInr());
                if (over.signum() > 0) {
                    months++;
                    total = total.add(over);
                    if (penalties.contains(new Penalty(item.id(), e.getKey()))) {
                        penalised++;
                    }
                }
            }
            if (months > 0) {
                report.add(new ItemOverspend(item, months, total, penalised));
            }
        }
        report.sort(Comparator.comparingInt(ItemOverspend::monthsOverspent).reversed()
                .thenComparing(Comparator.comparing(ItemOverspend::totalOverspentInr).reversed()));
        return List.copyOf(report);
    }
}
