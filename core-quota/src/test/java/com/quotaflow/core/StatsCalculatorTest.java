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
        assertEquals(bd("3000.00"), s.projectedSpendInr());    // 100 * 30
        assertEquals(bd("4000"), s.dynamicBudgetInr());
        assertEquals(bd("-1000.00"), s.projectedDynamicOverInr());
    }

    @Test
    void overProjectionIsPositive() {
        MonthStats s = StatsCalculator.compute(ITEMS, List.of(spend("a", "2025-04-01", "1000")),
                LocalDate.parse("2025-04-01"));
        assertEquals(bd("26000.00"), s.projectedDynamicOverInr()); // 1000*30 - 4000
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
    void last7DaysIsZeroFilledAndOldestFirst() {
        List<Expense> ex = List.of(spend("a", "2025-04-09", "40"), spend("a", "2025-04-09", "10"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-10"));
        assertEquals(7, s.last7Days().size());
        assertEquals(LocalDate.parse("2025-04-04"), s.last7Days().get(0).date());
        assertEquals(LocalDate.parse("2025-04-10"), s.last7Days().get(6).date());
        assertEquals(bd("50"), s.last7Days().get(5).spentInr());
        assertEquals(0, s.last7Days().get(6).spentInr().signum());
    }

    @Test
    void last7DaysDoesNotIncludePreviousMonth() {
        List<Expense> ex = List.of(spend("a", "2025-03-30", "500"));
        MonthStats s = StatsCalculator.compute(ITEMS, ex, LocalDate.parse("2025-04-02"));
        assertTrue(s.last7Days().stream().allMatch(d -> d.spentInr().signum() == 0));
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
