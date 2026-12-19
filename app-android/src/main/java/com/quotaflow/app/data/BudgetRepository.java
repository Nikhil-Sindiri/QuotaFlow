package com.quotaflow.app.data;

import android.content.Context;
import com.quotaflow.core.BackupData;
import com.quotaflow.core.BudgetItem;
import com.quotaflow.core.Expense;
import com.quotaflow.core.MonthStats;
import com.quotaflow.core.MonthSummary;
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

    /** Inserts the seed items and default income on first run; safe to call repeatedly. */
    public void ensureSeeded() {
        db.runInTransaction(() -> {
            if (db.budgetItemDao().count() == 0) {
                List<BudgetItemEntity> seeded = new ArrayList<>();
                List<BudgetItem> items = SeedData.defaultItems();
                for (int i = 0; i < items.size(); i++) {
                    seeded.add(BudgetItemEntity.from(items.get(i), i));
                }
                db.budgetItemDao().upsertAll(seeded);
            }
            if (db.settingsDao().getSettings() == null) {
                db.settingsDao().upsertSettings(
                        AppSettingsEntity.create(SeedData.DEFAULT_MONTHLY_INCOME_INR));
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
        for (ExpenseEntity e : expenseEntities(month)) {
            expenses.add(e.toCore());
        }
        return QuotaCalculator.summarize(incomeFor(month), items, expenses, today);
    }

    public MonthStats loadStats(LocalDate today) {
        List<Expense> expenses = new ArrayList<>();
        for (ExpenseEntity e : expenseEntities(YearMonth.from(today))) {
            expenses.add(e.toCore());
        }
        return StatsCalculator.compute(loadItems(), expenses, today);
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

    public BigDecimal incomeFor(YearMonth month) {
        MonthIncomeEntity override = db.settingsDao().getMonthIncome(month.toString());
        if (override != null) {
            return override.incomeInr;
        }
        AppSettingsEntity settings = db.settingsDao().getSettings();
        return settings != null ? settings.defaultIncomeInr : SeedData.DEFAULT_MONTHLY_INCOME_INR;
    }

    public long addExpense(String itemId, LocalDate date, BigDecimal amountInr, String note) {
        return db.expenseDao().insert(ExpenseEntity.create(itemId, date, amountInr, note));
    }

    public void deleteItem(String itemId) {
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
        BigDecimal[] defaultIncome = new BigDecimal[1];
        db.runInTransaction(() -> {
            items.addAll(loadItems());
            for (ExpenseEntity e : db.expenseDao().getAll()) {
                expenses.add(new BackupData.BackupExpense(e.itemId, e.date, e.amountInr, e.note));
            }
            for (MonthIncomeEntity m : db.settingsDao().getAllMonthIncomes()) {
                months.put(m.yearMonth, m.incomeInr);
            }
            AppSettingsEntity settings = db.settingsDao().getSettings();
            defaultIncome[0] = settings != null
                    ? settings.defaultIncomeInr : SeedData.DEFAULT_MONTHLY_INCOME_INR;
        });
        return new BackupData(defaultIncome[0], months, items, expenses);
    }

    /** Replaces all existing data with the backup, atomically. */
    public void importBackup(BackupData data) {
        db.runInTransaction(() -> {
            db.budgetItemDao().deleteAll();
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
        });
    }
}
