package com.quotaflow.core;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuotaCalculatorTest {
    private static final BigDecimal INCOME = SeedData.DEFAULT_MONTHLY_INCOME_INR;

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    private static BudgetItem dyn(String id, String quota) {
        return new BudgetItem(id, id, bd(quota), BudgetMode.DYNAMIC);
    }

    private static Expense spend(String id, String date, String amt) {
        return new Expense(id, LocalDate.parse(date), bd(amt));
    }

    private static ItemQuota only(MonthSummary s) {
        return s.items().get(0);
    }

    // ---- month-end rollovers ----

    @ParameterizedTest
    @CsvSource({
            "2025-01-01, 31", "2025-01-31, 1",
            "2025-02-01, 28", "2025-02-28, 1",
            "2024-02-01, 29", "2024-02-29, 1", // leap year
            "2100-02-28, 1",                   // 2100 is not a leap year
            "2025-04-01, 30", "2025-04-30, 1",
            "2025-12-15, 17"
    })
    void remainingDaysIncludesToday(String date, int expected) {
        assertEquals(expected, QuotaCalculator.remainingDays(LocalDate.parse(date)));
    }

    @Test
    void lastDayOfMonthGivesWholeRemainderToToday() {
        var s = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "3100")),
                List.of(spend("a", "2025-01-10", "100")), LocalDate.parse("2025-01-31"));
        assertEquals(1, s.remainingDays());
        assertEquals(bd("3000.00"), only(s).dailyQuotaInr());
    }

    @Test
    void newMonthResetsSpendingAndQuota() {
        List<Expense> ex = List.of(spend("a", "2025-01-31", "3000"));
        var jan = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "3100")), ex, LocalDate.parse("2025-01-31"));
        var feb = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "3100")), ex, LocalDate.parse("2025-02-01"));
        assertEquals(bd("100.00"), only(jan).dailyQuotaInr());
        assertEquals(0, only(feb).spentInMonthInr().signum());
        assertEquals(bd("110.71"), only(feb).dailyQuotaInr()); // 3100 / 28
    }

    @Test
    void sameSpendYieldsDifferentQuotaAcrossMonthLengths() {
        List<Expense> none = List.of();
        var leap = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "2900")), none, LocalDate.parse("2024-02-01"));
        var nonLeap = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "2800")), none, LocalDate.parse("2025-02-01"));
        assertEquals(bd("100.00"), only(leap).dailyQuotaInr());
        assertEquals(bd("100.00"), only(nonLeap).dailyQuotaInr());
    }

    @Test
    void underspendingRaisesAndOverspendingLowersFutureQuota() {
        var item = List.of(dyn("a", "3000"));
        var base = QuotaCalculator.summarize(INCOME, item, List.of(), LocalDate.parse("2025-04-11"));
        var under = QuotaCalculator.summarize(INCOME, item, List.of(spend("a", "2025-04-05", "100")),
                LocalDate.parse("2025-04-11"));
        var over = QuotaCalculator.summarize(INCOME, item, List.of(spend("a", "2025-04-05", "1000")),
                LocalDate.parse("2025-04-11"));
        assertEquals(bd("150.00"), only(base).dailyQuotaInr()); // 3000 / 20
        assertTrue(only(under).dailyQuotaInr().compareTo(only(base).dailyQuotaInr()) < 0);
        assertTrue(only(over).dailyQuotaInr().compareTo(only(under).dailyQuotaInr()) < 0);
    }

    @Test
    void editingMonthlyQuotaRecalculatesImmediately() {
        BudgetItem item = dyn("a", "3000");
        LocalDate today = LocalDate.parse("2025-04-11");
        var before = QuotaCalculator.summarize(INCOME, List.of(item), List.of(), today);
        var after = QuotaCalculator.summarize(INCOME, List.of(item.withMonthlyQuota(bd("4000"))), List.of(), today);
        assertEquals(bd("150.00"), only(before).dailyQuotaInr());
        assertEquals(bd("200.00"), only(after).dailyQuotaInr());
    }

    // ---- overspend / negative remaining ----

    @Test
    void overspendGivesNegativeRemainingAndNegativeDailyQuota() {
        var s = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "1000")),
                List.of(spend("a", "2025-04-02", "1300")), LocalDate.parse("2025-04-21"));
        ItemQuota q = only(s);
        assertEquals(bd("-300"), q.remainingInr());
        assertTrue(q.isOverspent());
        assertEquals(bd("-30.00"), q.dailyQuotaInr()); // 10 days left
    }

    @Test
    void overspendOnLastDayStillDividesByOne() {
        var s = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "1000")),
                List.of(spend("a", "2025-04-30", "1500")), LocalDate.parse("2025-04-30"));
        assertEquals(1, s.remainingDays());
        assertEquals(bd("-500.00"), only(s).dailyQuotaInr());
    }

    @Test
    void overspendInOneItemDoesNotLeakIntoAnother() {
        var s = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "1000"), dyn("b", "1000")),
                List.of(spend("a", "2025-04-02", "2000")), LocalDate.parse("2025-04-21"));
        assertTrue(s.items().get(0).isOverspent());
        assertFalse(s.items().get(1).isOverspent());
        assertEquals(bd("-100.00"), s.items().get(0).dailyQuotaInr());
        assertEquals(bd("100.00"), s.items().get(1).dailyQuotaInr());
        assertEquals(bd("0.00"), s.dailyQuotaInr());
    }

    @Test
    void todayLeftSubtractsTodaysSpendFromTodaysShare() {
        // 3000 over 20 days left => 150/day; 40 spent today => 110 left, while dailyQuota reflects tomorrow's view.
        var s = QuotaCalculator.summarize(INCOME, List.of(dyn("a", "3000")),
                List.of(spend("a", "2025-04-11", "40")), LocalDate.parse("2025-04-11"));
        assertEquals(bd("110.00"), only(s).todayLeftInr());
    }

    // ---- FIXED <-> DYNAMIC toggles ----

    @Test
    void fixedItemsAreExcludedFromDailyDivision() {
        BudgetItem rent = new BudgetItem("rent", "PG Rent", bd("18000"), BudgetMode.FIXED);
        var s = QuotaCalculator.summarize(INCOME, List.of(rent, dyn("a", "3000")), List.of(),
                LocalDate.parse("2025-04-11"));
        assertEquals(0, s.items().get(0).dailyQuotaInr().signum());
        assertEquals(bd("150.00"), s.dailyQuotaInr());
    }

    @Test
    void togglingFixedToDynamicAddsItToDailyQuota() {
        BudgetItem gym = new BudgetItem("gym", "Gym", bd("1460"), BudgetMode.FIXED);
        LocalDate today = LocalDate.parse("2025-04-11");
        var fixed = QuotaCalculator.summarize(INCOME, List.of(gym), List.of(), today);
        var dynamic = QuotaCalculator.summarize(INCOME, List.of(gym.withMode(BudgetMode.DYNAMIC)), List.of(), today);
        assertEquals(0, fixed.dailyQuotaInr().signum());
        assertEquals(bd("73.00"), dynamic.dailyQuotaInr()); // 1460 / 20
    }

    @Test
    void togglingDynamicToFixedRemovesItButKeepsSpendTracked() {
        BudgetItem a = dyn("a", "3000");
        List<Expense> ex = List.of(spend("a", "2025-04-05", "500"));
        LocalDate today = LocalDate.parse("2025-04-11");
        var dynamic = QuotaCalculator.summarize(INCOME, List.of(a), ex, today);
        var fixed = QuotaCalculator.summarize(INCOME, List.of(a.withMode(BudgetMode.FIXED)), ex, today);
        assertEquals(bd("125.00"), dynamic.dailyQuotaInr());
        assertEquals(0, fixed.dailyQuotaInr().signum());
        assertEquals(bd("500"), only(fixed).spentInMonthInr());
        assertEquals(bd("2500"), only(fixed).remainingInr());
    }

    @Test
    void togglingRoundTripIsLossless() {
        BudgetItem a = dyn("a", "3000");
        List<Expense> ex = List.of(spend("a", "2025-04-05", "500"));
        LocalDate today = LocalDate.parse("2025-04-11");
        var original = QuotaCalculator.summarize(INCOME, List.of(a), ex, today);
        var roundTrip = QuotaCalculator.summarize(INCOME,
                List.of(a.withMode(BudgetMode.FIXED).withMode(BudgetMode.DYNAMIC)), ex, today);
        assertEquals(original, roundTrip);
    }

    // ---- seed data ----

    @Test
    void seedBudgetAllocationAndDailyQuotaOnFirstOfJanuary() {
        var s = QuotaCalculator.summarize(INCOME, SeedData.defaultItems(), List.of(), LocalDate.parse("2025-01-01"));
        // allocated = 18000 + 872 + 30160 dynamic = 49032 -> unallocated 84790
        assertEquals(bd("84790"), s.unallocatedInr());
        // dynamic total 30160 / 31 = 972.90; per-item rounding makes the sum approximate
        assertTrue(s.dailyQuotaInr().subtract(bd("972.90")).abs().compareTo(bd("0.10")) <= 0);
    }

    @Test
    void penalisedOverspendReducesNextMonthOnly() {
        BudgetItem item = new BudgetItem("p", "P", bd("3600"), BudgetMode.DYNAMIC);
        List<Expense> jan = List.of(new Expense("p", LocalDate.of(2026, 1, 10), bd("4000")));
        LocalDate feb = LocalDate.of(2026, 2, 1);
        java.util.Set<Penalty> pen = java.util.Set.of(new Penalty("p", java.time.YearMonth.of(2026, 1)));

        ItemQuota without = QuotaCalculator.summarize(bd("10000"), List.of(item), jan, feb).items().get(0);
        ItemQuota with = QuotaCalculator.summarize(bd("10000"), List.of(item), jan, feb, pen).items().get(0);

        assertEquals(0, without.remainingInr().compareTo(bd("3600")));
        assertEquals(0, with.carriedOverInr().compareTo(bd("400")));
        assertEquals(0, with.remainingInr().compareTo(bd("3200")));
    }

    @Test
    void carryChainsOnlyThroughPenalisedMonthsAndUnderspendNeverCarries() {
        BudgetItem item = new BudgetItem("p", "P", bd("1000"), BudgetMode.DYNAMIC);
        List<Expense> ex = List.of(
                new Expense("p", LocalDate.of(2026, 1, 5), bd("1500")),
                new Expense("p", LocalDate.of(2026, 2, 5), bd("1000")));
        LocalDate mar = LocalDate.of(2026, 3, 1);
        java.time.YearMonth jan = java.time.YearMonth.of(2026, 1);
        java.time.YearMonth feb = java.time.YearMonth.of(2026, 2);

        java.util.Set<Penalty> both = java.util.Set.of(new Penalty("p", jan), new Penalty("p", feb));
        assertEquals(0, QuotaCalculator.summarize(bd("5000"), List.of(item), ex, mar, both)
                .items().get(0).carriedOverInr().compareTo(bd("500")));

        java.util.Set<Penalty> janOnly = java.util.Set.of(new Penalty("p", jan));
        assertEquals(0, QuotaCalculator.summarize(bd("5000"), List.of(item), ex, mar, janOnly)
                .items().get(0).carriedOverInr().signum());

        List<Expense> under = List.of(new Expense("p", LocalDate.of(2026, 1, 5), bd("200")));
        java.util.Set<Penalty> pen = java.util.Set.of(new Penalty("p", jan));
        assertEquals(0, QuotaCalculator.summarize(bd("5000"), List.of(item), under, LocalDate.of(2026, 2, 1), pen)
                .items().get(0).carriedOverInr().signum());
    }
}
