package com.quotaflow.core;

import static org.junit.jupiter.api.Assertions.*;

import com.quotaflow.core.MonthStats.ItemSpend;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class StatsCalculatorTest {
    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    private static Expense spend(String id, String date, String amt) {
        return new Expense(id, LocalDate.parse(date), bd(amt));
    }

    private static final List<BudgetItem> ITEMS = List.of(
            new BudgetItem("a", "A", bd("3000"), BudgetMode.DYNAMIC),
            new BudgetItem("b", "B", bd("1000"), BudgetMode.DYNAMIC),
            new BudgetItem("rent", "Rent", bd("18000"), BudgetMode.FIXED));

    @Test
    void totalsAverageAndProjection() {
        List<Expense> ex = List.of(
                spend("a", "2025-04-02", "300"),
                spend("b", "2025-04-05", "100"),
                spend("a", "2025-04-10", "600"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-10"));
        assertEquals(bd("1000"), s.totalSpentInr());
        assertEquals(3, s.expenseCount());
        assertEquals(bd("100.00"), s.avgDailySpendInr());      // 1000 / 10 days
        assertEquals(bd("4000"), s.dynamicBudgetInr());
    }

    @Test
    void itemsAreRankedBySpendWithShares() {
        List<Expense> ex = List.of(spend("a", "2025-04-02", "300"), spend("b", "2025-04-03", "100"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-10"));
        List<ItemSpend> r = s.byItem();
        assertEquals(2, r.size());
        assertEquals("a", r.get(0).item().id());
        assertEquals(75, r.get(0).sharePercent());
        assertEquals(25, r.get(1).sharePercent());
    }

    @Test
    void ignoresOtherMonths() {
        List<Expense> ex = List.of(spend("a", "2025-03-31", "999"), spend("a", "2025-04-01", "50"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-02"));
        assertEquals(bd("50"), s.totalSpentInr());
        assertEquals(1, s.expenseCount());
    }

    @Test
    void dailyDynamicSplitsEachDayByItemAndSumsToTheTotal() {
        List<Expense> ex = List.of(
                spend("a", "2025-04-02", "300"),
                spend("a", "2025-04-02", "100"),
                spend("b", "2025-04-02", "50"),
                spend("rent", "2025-04-02", "5000"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-03"));
        MonthStats.DaySpend day = s.dailyDynamic().get(1);
        assertEquals(bd("400"), day.byItem().get("a"));
        assertEquals(bd("50"), day.byItem().get("b"));
        assertFalse(day.byItem().containsKey("rent"));
        assertEquals(day.spentInr(), day.byItem().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        assertTrue(s.dailyDynamic().get(0).byItem().isEmpty());
    }

    @Test
    void dailyDynamicCoversEveryDayAndIgnoresFixedItems() {
        List<Expense> ex = List.of(
                spend("a", "2025-04-02", "300"),
                spend("rent", "2025-04-02", "5000"),
                spend("b", "2025-04-04", "50"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-05"));
        assertEquals(5, s.dailyDynamic().size());
        assertEquals(bd("300"), s.dailyDynamic().get(1).spentInr());
        assertEquals(bd("50"), s.dailyDynamic().get(3).spentInr());
        assertEquals(bd("133.33"), s.dailyQuotaInr());  // 4000 / 30
    }

    @Test
    void itemSpendCarriesPreviousMonthForComparison() {
        List<Expense> ex = List.of(spend("a", "2025-03-20", "700"), spend("a", "2025-04-03", "300"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-10"));
        assertEquals(bd("300"), s.byItem().get(0).spentInr());
        assertEquals(bd("700"), s.byItem().get(0).previousSpentInr());
    }

    @Test
    void overspendReportCountsMonthsTotalsAndPenalties() {
        List<Expense> ex = List.of(
                spend("a", "2025-02-03", "3500"),   // over by 500
                spend("a", "2025-03-03", "2000"),   // under
                spend("a", "2025-04-03", "3200"),   // over by 200
                spend("rent", "2025-04-03", "99999"));
        java.util.Set<Penalty> pen = java.util.Set.of(new Penalty("a", java.time.YearMonth.of(2025, 2)));
        List<MonthStats.ItemOverspend> r = StatsCalculator.overspendReport(ITEMS, ex, pen,
                java.time.YearMonth.of(2025, 4));
        assertEquals(1, r.size());
        assertEquals(2, r.get(0).monthsOverspent());
        assertEquals(bd("700"), r.get(0).totalOverspentInr());
        assertEquals(1, r.get(0).monthsPenalised());
        assertTrue(StatsCalculator.overspendReport(ITEMS, ex, pen, java.time.YearMonth.of(2025, 1)).isEmpty());
    }

    @Test
    void busiestDayAndEmptyMonth() {
        List<Expense> ex = List.of(spend("a", "2025-04-02", "100"), spend("b", "2025-04-03", "400"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-10"));
        assertEquals(LocalDate.parse("2025-04-03"), s.busiestDay().date());

        MonthStats empty = StatsCalculator.compute(ITEMS, List.of(), LocalDate.parse("2025-04-10"));
        assertNull(empty.busiestDay());
        assertEquals(0, empty.totalSpentInr().signum());
        assertTrue(empty.byItem().isEmpty());
    }

    @Test
    void fixedItemSpendCountsInTotalButNotDynamic() {
        MonthStats s = StatsCalculator.compute(ITEMS, List.of(spend("rent", "2025-04-01", "18000")),
                LocalDate.parse("2025-04-01"));
        assertEquals(bd("18000"), s.totalSpentInr());
        assertEquals(0, s.dynamicSpentInr().signum());
    }
}
