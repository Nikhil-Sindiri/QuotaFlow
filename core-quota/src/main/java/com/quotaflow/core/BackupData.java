package com.quotaflow.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Full snapshot of the app's data.
 *
 * @param monthIncomes per-month income overrides keyed by ISO year-month, e.g. "2026-12"
 */
public record BackupData(
        BigDecimal defaultIncomeInr,
        Map<String, BigDecimal> monthIncomes,
        List<BudgetItem> items,
        List<BackupExpense> expenses,
        List<Commitment> commitments,
        List<CommitmentPayment> commitmentPayments,
        List<Holding> holdings) {

    public BackupData(BigDecimal defaultIncomeInr, Map<String, BigDecimal> monthIncomes,
                      List<BudgetItem> items, List<BackupExpense> expenses,
                      List<Commitment> commitments, List<CommitmentPayment> commitmentPayments) {
        this(defaultIncomeInr, monthIncomes, items, expenses, commitments, commitmentPayments, List.of());
    }

    public BackupData(BigDecimal defaultIncomeInr, Map<String, BigDecimal> monthIncomes,
                      List<BudgetItem> items, List<BackupExpense> expenses) {
        this(defaultIncomeInr, monthIncomes, items, expenses, List.of(), List.of());
    }

    public record BackupExpense(String itemId, LocalDate date, BigDecimal amountInr, String note) {
    }
}
