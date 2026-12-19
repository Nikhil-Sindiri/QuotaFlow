package com.quotaflow.app.data;

import android.content.Context;
import com.quotaflow.core.BackupData;
import com.quotaflow.core.AssetPlan;
import com.quotaflow.core.AssetPlanner;
import com.quotaflow.core.BudgetItem;
import com.quotaflow.core.Holding;
import com.quotaflow.core.NetWorth;
import com.quotaflow.core.NetWorthCalculator;
import com.quotaflow.core.Commitment;
import com.quotaflow.core.CommitmentPayment;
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

    public AssetPlan loadAssetPlan(LocalDate today) {
        YearMonth month = YearMonth.from(today);
        List<Commitment> commitments = new ArrayList<>();
        List<CommitmentPayment> payments = new ArrayList<>();
        BigDecimal[] unallocated = new BigDecimal[1];
        db.runInTransaction(() -> {
            unallocated[0] = loadSummary(today).unallocatedInr();
            for (CommitmentEntity e : db.commitmentDao().getAll()) {
                commitments.add(e.toCore());
            }
            for (CommitmentPaymentEntity e : db.commitmentDao().getAllPayments()) {
                payments.add(new CommitmentPayment(e.commitmentId, YearMonth.parse(e.month), e.amountInr));
            }
        });
        return AssetPlanner.plan(unallocated[0], commitments, payments, month);
    }

    public void addCommitment(String name, BigDecimal plannedInr, int sortOrder) {
        Commitment c = new Commitment(java.util.UUID.randomUUID().toString(), name, plannedInr);
        db.commitmentDao().upsert(CommitmentEntity.from(c, sortOrder));
    }

    public void updateCommitment(Commitment commitment, int sortOrder) {
        db.commitmentDao().upsert(CommitmentEntity.from(commitment, sortOrder));
    }

    public void deleteCommitment(String id) {
        db.commitmentDao().deleteById(id);
    }

    public void markCommitmentPaid(String id, YearMonth month, BigDecimal amountInr) {
        db.commitmentDao().upsertPayment(CommitmentPaymentEntity.create(id, month.toString(), amountInr));
    }

    public void unmarkCommitmentPaid(String id, YearMonth month) {
        db.commitmentDao().deletePayment(id, month.toString());
    }

    public List<Holding> loadHoldings() {
        List<Holding> holdings = new ArrayList<>();
        for (HoldingEntity e : db.holdingDao().getAll()) {
            holdings.add(e.toCore());
        }
        return holdings;
    }

    public NetWorth loadNetWorth() {
        return NetWorthCalculator.compute(loadHoldings());
    }

    public void addHolding(String name, com.quotaflow.core.AssetClass assetClass,
                           BigDecimal investedInr, BigDecimal currentInr, int sortOrder) {
        Holding h = new Holding(java.util.UUID.randomUUID().toString(), name, assetClass, investedInr, currentInr);
        db.holdingDao().upsert(HoldingEntity.from(h, sortOrder));
    }

    public void updateHolding(Holding holding, int sortOrder) {
        db.holdingDao().upsert(HoldingEntity.from(holding, sortOrder));
    }

    public void deleteHolding(String id) {
        db.holdingDao().deleteById(id);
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
                    ? settings.defaultIncomeInr : BigDecimal.ZERO;
        });
        List<Commitment> commitments = new ArrayList<>();
        List<CommitmentPayment> payments = new ArrayList<>();
        db.runInTransaction(() -> {
            for (CommitmentEntity e : db.commitmentDao().getAll()) {
                commitments.add(e.toCore());
            }
            for (CommitmentPaymentEntity e : db.commitmentDao().getAllPayments()) {
                payments.add(new CommitmentPayment(e.commitmentId, YearMonth.parse(e.month), e.amountInr));
            }
        });
        return new BackupData(defaultIncome[0], months, items, expenses, commitments, payments, loadHoldings());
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

            db.commitmentDao().deleteAll();
            List<CommitmentEntity> commitments = new ArrayList<>();
            for (int i = 0; i < data.commitments().size(); i++) {
                commitments.add(CommitmentEntity.from(data.commitments().get(i), i));
            }
            db.commitmentDao().upsertAll(commitments);
            List<CommitmentPaymentEntity> payments = new ArrayList<>();
            for (CommitmentPayment p : data.commitmentPayments()) {
                payments.add(CommitmentPaymentEntity.create(p.commitmentId(), p.month().toString(), p.amountInr()));
            }
            db.commitmentDao().upsertPayments(payments);

            db.holdingDao().deleteAll();
            List<HoldingEntity> holdings = new ArrayList<>();
            for (int i = 0; i < data.holdings().size(); i++) {
                holdings.add(HoldingEntity.from(data.holdings().get(i), i));
            }
            db.holdingDao().upsertAll(holdings);
        });
    }
}
