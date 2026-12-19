package com.quotaflow.core;

import static org.junit.jupiter.api.Assertions.*;

import com.quotaflow.core.BackupData.BackupExpense;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BackupCodecTest {
    private static BackupData sample() {
        return new BackupData(
                SeedData.DEFAULT_MONTHLY_INCOME_INR,
                Map.of("2026-12", new BigDecimal("140000.50")),
                SeedData.defaultItems(),
                List.of(
                        new BackupExpense("misc", LocalDate.parse("2026-12-03"), new BigDecimal("249.75"), "Lunch, \"office\""),
                        new BackupExpense("gym", LocalDate.parse("2026-12-04"), new BigDecimal("1460"), null)));
    }

    @Test
    void roundTripPreservesEverything() {
        BackupData original = sample();
        BackupData restored = BackupCodec.fromJson(BackupCodec.toJson(original));
        assertEquals(original.defaultIncomeInr().compareTo(restored.defaultIncomeInr()), 0);
        assertEquals(original.monthIncomes().keySet(), restored.monthIncomes().keySet());
        assertEquals(0, original.monthIncomes().get("2026-12").compareTo(restored.monthIncomes().get("2026-12")));
        assertEquals(original.items(), restored.items());
        assertEquals(original.expenses().size(), restored.expenses().size());
        assertEquals("Lunch, \"office\"", restored.expenses().get(0).note());
        assertNull(restored.expenses().get(1).note());
        assertEquals(LocalDate.parse("2026-12-03"), restored.expenses().get(0).date());
    }

    @Test
    void restoredDataGivesSameQuotaSummary() {
        BackupData original = sample();
        BackupData restored = BackupCodec.fromJson(BackupCodec.toJson(original));
        LocalDate today = LocalDate.parse("2026-12-10");
        assertEquals(summary(original, today), summary(restored, today));
    }

    private static MonthSummary summary(BackupData d, LocalDate today) {
        List<Expense> ex = d.expenses().stream()
                .map(e -> new Expense(e.itemId(), e.date(), e.amountInr())).toList();
        return QuotaCalculator.summarize(d.defaultIncomeInr(), d.items(), ex, today);
    }

    @Test
    void rejectsGarbage() {
        assertThrows(BackupFormatException.class, () -> BackupCodec.fromJson("not json"));
        assertThrows(BackupFormatException.class, () -> BackupCodec.fromJson("[]"));
        assertThrows(BackupFormatException.class, () -> BackupCodec.fromJson("{}"));
    }

    @Test
    void rejectsUnsupportedVersion() {
        String json = BackupCodec.toJson(sample()).replace("\"version\": 1", "\"version\": 99");
        BackupFormatException e = assertThrows(BackupFormatException.class, () -> BackupCodec.fromJson(json));
        assertTrue(e.getMessage().contains("99"));
    }

    @Test
    void rejectsExpenseForUnknownItem() {
        BackupData bad = new BackupData(BigDecimal.TEN, Map.of(), SeedData.defaultItems(),
                List.of(new BackupExpense("ghost", LocalDate.parse("2026-12-03"), BigDecimal.ONE, null)));
        assertThrows(BackupFormatException.class, () -> BackupCodec.fromJson(BackupCodec.toJson(bad)));
    }

    @Test
    void rejectsDuplicateItemIds() {
        BudgetItem a = new BudgetItem("a", "A", BigDecimal.ONE, BudgetMode.FIXED);
        BackupData bad = new BackupData(BigDecimal.TEN, Map.of(), List.of(a, a), List.of());
        assertThrows(BackupFormatException.class, () -> BackupCodec.fromJson(BackupCodec.toJson(bad)));
    }

    @Test
    void rejectsNegativeAmountsAndBadDatesAndModes() {
        String base = BackupCodec.toJson(sample());
        assertThrows(BackupFormatException.class,
                () -> BackupCodec.fromJson(base.replace("249.75", "-249.75")));
        assertThrows(BackupFormatException.class,
                () -> BackupCodec.fromJson(base.replace("2026-12-03", "2026-13-45")));
        assertThrows(BackupFormatException.class,
                () -> BackupCodec.fromJson(base.replaceFirst("\"FIXED\"", "\"WEIRD\"")));
    }
}
