package com.quotaflow.app.data;

import android.content.Context;
import com.quotaflow.core.BackupData;
import com.quotaflow.core.BudgetItem;
import com.quotaflow.core.Expense;
import com.quotaflow.core.MonthStats;
import com.quotaflow.core.MonthSummary;
import com.quotaflow.core.Penalty;
import com.quotaflow.core.QuotaCalculator;
import com.quotaflow.core.SeedData;
import com.quotaflow.core.StatsCalculator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Blocking API: call every method from a background thread (Room rejects main-thread queries).
 */
public class BudgetRepository {
    private final AppDatabase db;

    public BudgetRepository(Context context) {
        this.db = AppDatabase.get(context);
    }

    /** True on a fresh install, before the user has finished (or restored a backup in) the first-run setup. */
    public boolean needsSetup() {
        return db.settingsDao().getSettings() == null && db.budgetItemDao().count() == 0;
    }

    public void completeSetup(BigDecimal monthlyIncomeInr, boolean useStarterCategories) {
        db.runInTransaction(() -> {
            db.settingsDao().upsertSettings(AppSettingsEntity.create(monthlyIncomeInr));
            if (useStarterCategories) {
                List<BudgetItem> items = SeedData.starterCategories();
                List<BudgetItemEntity> entities = new ArrayList<>();
                for (int i = 0; i < items.size(); i++) {
                    entities.add(BudgetItemEntity.from(items.get(i), i));
                }
                db.budgetItemDao().upsertAll(entities);
            }
        });
    }

    public MonthSummary loadSummary(LocalDate today) {
        YearMonth month = YearMonth.from(today);
        List<BudgetItem> items = new ArrayList<>();
        for (BudgetItemEntity e : db.budgetItemDao().getAll()) {
            items.add(e.toCore());
        }
        List<Expense> expenses = new ArrayList<>();
        for (ExpenseEntity e : db.expenseDao().getAll()) {
            expenses.add(e.toCore());
        }
        return QuotaCalculator.summarize(incomeFor(month), items, expenses, today, loadPenalties());
    }

    private java.util.Set<Penalty> loadPenalties() {
        java.util.Set<Penalty> penalties = new java.util.HashSet<>();
        for (PenaltyEntity p : db.penaltyDao().getAll()) {
            penalties.add(new Penalty(p.itemId, YearMonth.parse(p.month)));
        }
        return penalties;
    }

    /** Marks or unmarks the item's overspend in {@code month} to be deducted from the next month. */
    public void setPenalized(String itemId, YearMonth month, boolean penalize) {
        if (penalize) {
            db.penaltyDao().insert(PenaltyEntity.create(itemId, month.toString()));
        } else {
            db.penaltyDao().delete(itemId, month.toString());
        }
    }

    /** Date of the earliest recorded payment, or {@code fallback} when there are none. */
    public LocalDate earliestDate(LocalDate fallback) {
        LocalDate earliest = fallback;
        for (ExpenseEntity e : db.expenseDao().getAll()) {
            if (e.date.isBefore(earliest)) {
                earliest = e.date;
            }
        }
        return earliest;
    }

    /** Earliest month with a recorded payment, or {@code fallback} when there are none. */
    public YearMonth earliestMonth(YearMonth fallback) {
        YearMonth earliest = fallback;
        for (ExpenseEntity e : db.expenseDao().getAll()) {
            YearMonth m = YearMonth.from(e.date);
            if (m.isBefore(earliest)) {
                earliest = m;
            }
        }
        return earliest;
    }

    /** All payments in {@code month}, newest first, keyed by item id. */
    public Map<String, List<ExpenseEntity>> loadMonthExpenses(YearMonth month) {
        Map<String, List<ExpenseEntity>> byItem = new LinkedHashMap<>();
        for (ExpenseEntity e : expenseEntities(month)) {
            byItem.computeIfAbsent(e.itemId, k -> new ArrayList<>()).add(e);
        }
        return byItem;
    }

    public MonthStats loadStats(LocalDate today) {
        YearMonth month = YearMonth.from(today);
        List<Expense> expenses = new ArrayList<>();
        for (ExpenseEntity e : expenseEntities(month)) {
            expenses.add(e.toCore());
        }
        for (ExpenseEntity e : expenseEntities(month.minusMonths(1))) {
            expenses.add(e.toCore());
        }
        return StatsCalculator.compute(loadItems(), expenses, today);
    }

    public List<MonthStats.ItemOverspend> loadOverspendReport(YearMonth upTo) {
        List<Expense> expenses = new ArrayList<>();
        for (ExpenseEntity e : db.expenseDao().getAll()) {
            expenses.add(e.toCore());
        }
        return StatsCalculator.overspendReport(loadItems(), expenses, loadPenalties(), upTo);
    }

    public List<BudgetItem> loadItems() {
        List<BudgetItem> items = new ArrayList<>();
        for (BudgetItemEntity e : db.budgetItemDao().getAll()) {
            items.add(e.toCore());
        }
        return items;
    }

    public List<ExpenseEntity> expenseEntities(YearMonth month) {
        return db.expenseDao().inRange(month.atDay(1), month.plusMonths(1).atDay(1));
    }

    /** A month's own income if set, otherwise the most recent earlier month's income carried forward. */
    public BigDecimal incomeFor(YearMonth month) {
        MonthIncomeEntity override = db.settingsDao().getMonthIncome(month.toString());
        if (override != null) {
            return override.incomeInr;
        }
        MonthIncomeEntity carried = db.settingsDao().getLatestIncomeBefore(month.toString());
        if (carried != null) {
            return carried.incomeInr;
        }
        AppSettingsEntity settings = db.settingsDao().getSettings();
        return settings != null ? settings.defaultIncomeInr : BigDecimal.ZERO;
    }

    /** The latest {@code limit} expenses of every item, newest first, keyed by item id. */
    public Map<String, List<ExpenseEntity>> loadRecentExpenses(int limit) {
        Map<String, List<ExpenseEntity>> recent = new LinkedHashMap<>();
        for (BudgetItemEntity item : db.budgetItemDao().getAll()) {
            recent.put(item.id, db.expenseDao().recentForItem(item.id, limit));
        }
        return recent;
    }

    public long addExpense(String itemId, LocalDate date, BigDecimal amountInr, String note) {
        return db.expenseDao().insert(ExpenseEntity.create(itemId, date, amountInr, note));
    }

    public void deleteItem(String itemId) {
        db.penaltyDao().deleteForItem(itemId);
        db.budgetItemDao().deleteById(itemId);
    }

    public void updateExpense(ExpenseEntity expense) {
        db.expenseDao().update(expense);
    }

    public void deleteExpense(long expenseId) {
        db.expenseDao().deleteById(expenseId);
    }

    public void updateItem(BudgetItem item, int sortOrder) {
        db.budgetItemDao().upsert(BudgetItemEntity.from(item, sortOrder));
    }

    public void addItem(String name, BigDecimal monthlyQuotaInr, com.quotaflow.core.BudgetMode mode, int sortOrder) {
        String id = java.util.UUID.randomUUID().toString();
        db.budgetItemDao().upsert(BudgetItemEntity.from(new BudgetItem(id, name, monthlyQuotaInr, mode), sortOrder));
    }

    public void setMonthIncome(YearMonth month, BigDecimal incomeInr) {
        db.settingsDao().upsertMonthIncome(MonthIncomeEntity.create(month.toString(), incomeInr));
    }

    public void clearMonthIncome(YearMonth month) {
        db.settingsDao().clearMonthIncome(month.toString());
    }

    public void setDefaultIncome(BigDecimal incomeInr) {
        db.settingsDao().upsertSettings(AppSettingsEntity.create(incomeInr));
    }

    public BackupData exportBackup() {
        List<BackupData.BackupExpense> expenses = new ArrayList<>();
        Map<String, BigDecimal> months = new LinkedHashMap<>();
        List<BudgetItem> items = new ArrayList<>();
        List<Penalty> penalties = new ArrayList<>();
        BigDecimal[] defaultIncome = new BigDecimal[1];
        db.runInTransaction(() -> {
            items.addAll(loadItems());
            for (ExpenseEntity e : db.expenseDao().getAll()) {
                expenses.add(new BackupData.BackupExpense(e.itemId, e.date, e.amountInr, e.note));
            }
            for (MonthIncomeEntity m : db.settingsDao().getAllMonthIncomes()) {
                months.put(m.yearMonth, m.incomeInr);
            }
            penalties.addAll(loadPenalties());
            AppSettingsEntity settings = db.settingsDao().getSettings();
            defaultIncome[0] = settings != null
                    ? settings.defaultIncomeInr : BigDecimal.ZERO;
        });
        return new BackupData(defaultIncome[0], months, items, expenses, penalties);
    }

    /** Replaces all existing data with the backup, atomically. */
    public void importBackup(BackupData data) {
        db.runInTransaction(() -> {
            db.budgetItemDao().deleteAll();
            db.penaltyDao().deleteAll();
            db.settingsDao().deleteAllMonthIncomes();
            List<BudgetItemEntity> items = new ArrayList<>();
            for (int i = 0; i < data.items().size(); i++) {
                items.add(BudgetItemEntity.from(data.items().get(i), i));
            }
            db.budgetItemDao().upsertAll(items);
            for (Map.Entry<String, BigDecimal> m : data.monthIncomes().entrySet()) {
                db.settingsDao().upsertMonthIncome(MonthIncomeEntity.create(m.getKey(), m.getValue()));
            }
            db.settingsDao().upsertSettings(AppSettingsEntity.create(data.defaultIncomeInr()));
            List<ExpenseEntity> expenses = new ArrayList<>();
            for (BackupData.BackupExpense e : data.expenses()) {
                expenses.add(ExpenseEntity.create(e.itemId(), e.date(), e.amountInr(), e.note()));
            }
            db.expenseDao().insertAll(expenses);
            List<PenaltyEntity> penalties = new ArrayList<>();
            for (Penalty p : data.penalties()) {
                penalties.add(PenaltyEntity.create(p.itemId(), p.month().toString()));
            }
            db.penaltyDao().insertAll(penalties);
        });
    }
}
