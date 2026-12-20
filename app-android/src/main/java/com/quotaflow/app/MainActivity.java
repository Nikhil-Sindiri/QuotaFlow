package com.quotaflow.app;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;
import android.content.Intent;
import android.net.Uri;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.quotaflow.core.BackupCodec;
import com.quotaflow.core.BackupFormatException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.snackbar.Snackbar;
import com.quotaflow.app.data.BudgetRepository;
import com.quotaflow.core.BudgetItem;
import com.quotaflow.core.BudgetMode;
import com.quotaflow.core.ItemQuota;
import com.quotaflow.core.MonthSummary;
import android.widget.EditText;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import android.app.DatePickerDialog;
import android.widget.Button;
import com.quotaflow.app.data.ExpenseEntity;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final android.os.Handler midnightHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean setupShowing;
    private BudgetRepository repo;
    private ItemAdapter adapter;
    private MonthSummary current;
    // Null means "the current month", so the view follows the calendar across month ends.
    private YearMonth viewing;
    private YearMonth viewedMonth = YearMonth.now();
    private YearMonth earliestMonth = YearMonth.now();
    private LocalDate earliestDate = LocalDate.now();
    private TextView monthLabel;
    private RingView ring;
    private boolean replayHero = true;

    private final ActivityResultLauncher<String> exportLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"),
                    uri -> {
                        if (uri != null) {
                            io.execute(() -> exportTo(uri));
                        }
                    });
    private final ActivityResultLauncher<String[]> importLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (uri != null) {
                            io.execute(() -> importFrom(uri));
                        }
                    });
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        UiUtil.applySystemBarInsets(findViewById(R.id.root));
        setSupportActionBar(findViewById(R.id.toolbar));
        monthLabel = findViewById(R.id.monthLabel);
        ring = findViewById(R.id.ring);
        findViewById(R.id.editIncome).setOnClickListener(v -> showIncomeDialog());
        findViewById(R.id.prevMonth).setOnClickListener(v -> showMonth(viewedMonth.minusMonths(1)));
        findViewById(R.id.nextMonth).setOnClickListener(v -> showMonth(viewedMonth.plusMonths(1)));
        findViewById(R.id.monthPicker).setOnClickListener(v -> showMonthPicker());
        for (int id : new int[] {R.id.addExpense, R.id.addItem, R.id.statsButton, R.id.exportButton,
                R.id.importButton, R.id.editIncome, R.id.monthPicker}) {
            Springs.squish(findViewById(id));
        }
        repo = new BudgetRepository(getApplicationContext());

        adapter = new ItemAdapter((q, position) -> showEditItemDialog(q.item(), position),
                (e, itemName) -> showEditExpenseDialog(e),
                this::confirmDeleteExpense,
                (q, penalize) -> runThenReload(() -> repo.setPenalized(q.item().id(),
                        YearMonth.from(LocalDate.now()), penalize)));
        RecyclerView list = findViewById(R.id.items);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        ((com.google.android.material.chip.ChipGroup) findViewById(R.id.filterGroup))
                .setOnCheckedStateChangeListener((group, ids) -> {
                    int id = ids.isEmpty() ? R.id.filterAll : ids.get(0);
                    adapter.setFilter(id == R.id.filterFixed ? BudgetMode.FIXED
                            : id == R.id.filterDynamic ? BudgetMode.DYNAMIC : null);
                });
        findViewById(R.id.addExpense).setOnClickListener(v -> showAddExpenseDialog());
        findViewById(R.id.addItem).setOnClickListener(v -> showAddItemDialog());
        findViewById(R.id.statsButton).setOnClickListener(v -> startActivity(new Intent(this, StatsActivity.class)
                        .putExtra("month", viewedMonth.toString())));
        findViewById(R.id.exportButton).setOnClickListener(
                v -> exportLauncher.launch("quotaflow-backup-" + LocalDate.now() + ".json"));
        findViewById(R.id.importButton).setOnClickListener(v -> confirmImport());

        io.execute(this::reload);
    }

    @Override
    protected void onResume() {
        super.onResume();
        replayHero = true;
        io.execute(this::reload);
        scheduleMidnightRefresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        midnightHandler.removeCallbacksAndMessages(null);
    }

    /** Re-renders at the next local midnight so the quota rolls over while the app stays open. */
    private void scheduleMidnightRefresh() {
        midnightHandler.removeCallbacksAndMessages(null);
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now();
        long delay = java.time.Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(now.getZone()))
                .toMillis() + 1000;
        midnightHandler.postDelayed(() -> {
            io.execute(this::reload);
            scheduleMidnightRefresh();
        }, delay);
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        MorphSheet.trackTouch(getWindow().getDecorView(), ev);
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private void confirmImport() {
        new QfDialog(this)
                .setTitle("Import backup")
                .setMessage("This replaces ALL current data with the backup file.")
                .setPositiveButton("Choose file",
                        (d, w) -> importLauncher.launch(new String[]{"application/json", "text/plain"}))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String message) {
        runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_LONG).show());
    }

    /** Runs on the io executor. */
    private void exportTo(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) {
                throw new IOException("Cannot open destination");
            }
            out.write(BackupCodec.toJson(repo.exportBackup()).getBytes(StandardCharsets.UTF_8));
            toast("Backup saved");
        } catch (IOException e) {
            toast("Export failed: " + e.getMessage());
        }
    }

    /** Runs on the io executor. */
    private void importFrom(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IOException("Cannot open file");
            }
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) != -1) {
                buf.write(chunk, 0, n);
            }
            String json = buf.toString(StandardCharsets.UTF_8.name());
            repo.importBackup(BackupCodec.fromJson(json));
            toast("Backup restored");
            reload();
        } catch (BackupFormatException | IOException e) {
            toast("Import failed: " + e.getMessage());
        }
    }

    /** Must run on the io executor. */
    private void reload() {
        boolean setup = repo.needsSetup();
        YearMonth now = YearMonth.now();
        YearMonth month = viewing == null || !viewing.isBefore(now) ? now : viewing;
        boolean past = month.isBefore(now);
        LocalDate day = past ? month.atEndOfMonth() : LocalDate.now();
        MonthSummary s = repo.loadSummary(day);
        Map<String, List<ExpenseEntity>> recent = past
                ? repo.loadMonthExpenses(month) : repo.loadRecentExpenses(5);
        YearMonth earliest = repo.earliestMonth(now);
        LocalDate earliestDay = repo.earliestDate(LocalDate.now());
        runOnUiThread(() -> {
            earliestMonth = earliest;
            earliestDate = earliestDay;
            viewedMonth = month;
            render(month, past, s, recent);
            if (setup) {
                showSetupDialog();
            }
        });
    }

    private void showMonth(YearMonth month) {
        YearMonth now = YearMonth.now();
        if (month.isAfter(now)) {
            month = now;
        }
        if (month.isBefore(earliestMonth)) {
            month = earliestMonth;
        }
        viewing = month.equals(now) ? null : month;
        io.execute(this::reload);
    }

    private void showMonthPicker() {
        Map<String, String> names = new java.util.HashMap<>();
        if (current != null) {
            for (ItemQuota q : current.items()) {
                names.put(q.item().id(), q.item().name());
            }
        }
        new CalendarSheet(this, repo, io, names, earliestDate, YearMonth.now(), viewedMonth, this::showMonth).show();
    }

    private static String whole(BigDecimal v) {
        return UiUtil.money(v.setScale(0, java.math.RoundingMode.HALF_UP)).replaceAll("\\.00$", "");
    }

    private void render(YearMonth month, boolean past, MonthSummary s, Map<String, List<ExpenseEntity>> recent) {
        current = s;
        monthLabel.setText(UiUtil.monthName(month) + " ▾");
        ((TextView) findViewById(R.id.monthSub)).setText(past
                ? "Read-only · past month" : s.remainingDays() + " days left (incl. today)");
        findViewById(R.id.prevMonth).setVisibility(month.isAfter(earliestMonth) ? View.VISIBLE : View.INVISIBLE);
        findViewById(R.id.nextMonth).setVisibility(past ? View.VISIBLE : View.INVISIBLE);
        int editable = past ? View.GONE : View.VISIBLE;
        findViewById(R.id.addExpense).setVisibility(editable);
        findViewById(R.id.editIncome).setVisibility(editable);
        findViewById(R.id.addItem).setVisibility(editable);
        adapter.setReadOnly(past);
        BigDecimal fixed = BigDecimal.ZERO;
        BigDecimal dynamic = BigDecimal.ZERO;
        for (ItemQuota q : s.items()) {
            if (q.item().mode() == BudgetMode.FIXED) {
                fixed = fixed.add(q.item().monthlyQuotaInr());
            } else {
                dynamic = dynamic.add(q.item().monthlyQuotaInr());
            }
        }
        BigDecimal dynamicSpent = BigDecimal.ZERO;
        for (ItemQuota q : s.items()) {
            if (q.item().mode() == BudgetMode.DYNAMIC) {
                dynamicSpent = dynamicSpent.add(q.spentInMonthInr());
            }
        }
        BigDecimal left = dynamic.subtract(dynamicSpent);
        float used = dynamic.signum() == 0 ? 0f : dynamicSpent.floatValue() / dynamic.floatValue();
        ring.setFraction(used, replayHero);
        if (replayHero) {
            replayHero = false;
            adapter.replayBars();
            View leftView = findViewById(R.id.heroLeft);
            leftView.setPivotX(0f);
            leftView.setRotation(-5f);
            leftView.setScaleX(0.9f);
            leftView.setScaleY(0.9f);
            leftView.postDelayed(() -> {
                Springs.spring(leftView, androidx.dynamicanimation.animation.DynamicAnimation.ROTATION, 0f, 0.18f,
                        androidx.dynamicanimation.animation.SpringForce.STIFFNESS_LOW).start();
                Springs.spring(leftView, androidx.dynamicanimation.animation.DynamicAnimation.SCALE_X, 1f, 0.3f,
                        androidx.dynamicanimation.animation.SpringForce.STIFFNESS_LOW).start();
                Springs.spring(leftView, androidx.dynamicanimation.animation.DynamicAnimation.SCALE_Y, 1f, 0.3f,
                        androidx.dynamicanimation.animation.SpringForce.STIFFNESS_LOW).start();
            }, 650);
        }
        ((TextView) findViewById(R.id.ringPercent)).setText(Math.round(used * 100) + "%");
        TextView heroLeft = (TextView) findViewById(R.id.heroLeft);
        heroLeft.setText(whole(left));
        ((TextView) findViewById(R.id.heroSub)).setText("of " + whole(dynamic) + (past ? "" : " · " + s.remainingDays() + " days left"));
        ((TextView) findViewById(R.id.incomeValue)).setText(whole(s.incomeInr()));
        ((TextView) findViewById(R.id.fixedValue)).setText(whole(fixed));
        ((TextView) findViewById(R.id.unallocatedValue)).setText(whole(s.unallocatedInr()));
        TextView hint = findViewById(R.id.heroHint);
        hint.setVisibility(s.items().isEmpty() ? View.VISIBLE : View.GONE);
        hint.setText("No budget items yet. Tap \"+ Add budget item\" below.");
        adapter.submit(s.items(), recent);
    }

    private void showSetupDialog() {
        if (setupShowing) {
            return;
        }
        setupShowing = true;
        EditText income = UiUtil.decimalField(this, "Monthly take-home income (₹)", null);
        new QfDialog(this)
                .setTitle("Welcome! Let's set up")
                .setMessage("Enter your monthly income. You can change it any time by tapping Income on the top card.")
                .setView(form(income))
                .setCancelable(false)
                .setPositiveButton("Use starter categories", (d, w) -> finishSetup(income, true))
                .setNegativeButton("Start empty", (d, w) -> finishSetup(income, false))
                .setNeutralButton("Restore backup",
                        (d, w) -> importLauncher.launch(new String[]{"application/json", "text/plain"}))
                .setOnDismissListener(d -> setupShowing = false)
                .show();
    }

    private void finishSetup(EditText income, boolean starter) {
        BigDecimal value = UiUtil.parseAmount(income.getText());
        runThenReload(() -> repo.completeSetup(value == null ? BigDecimal.ZERO : value, starter));
    }

    private void runThenReload(Runnable work) {
        io.execute(() -> {
            work.run();
            reload();
        });
    }

    private void showAddExpenseDialog() {
        if (current == null) {
            return;
        }
        List<ItemQuota> items = new ArrayList<>();
        for (ItemQuota q : current.items()) {
            if (q.item().mode() == BudgetMode.DYNAMIC) {
                items.add(q);
            }
        }
        if (items.isEmpty()) {
            Toast.makeText(this, "No dynamic items to add expenses to", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> names = new ArrayList<>();
        for (ItemQuota q : items) {
            names.add(q.item().name());
        }
        DropdownField picker = new DropdownField(this, "Budget item", names);
        EditText amount = UiUtil.decimalField(this, "Amount (₹) *", null);
        EditText note = UiUtil.noteField(this, "Note (optional)", null);

        UiUtil.showValidated(new QfDialog(this)
                .setOrigin(findViewById(R.id.addExpense))
                .setTitle("Add expense")
                .setView(form(picker, amount, note))
                .setPositiveButton("Add", null)
                .setNegativeButton("Cancel", null), () -> {
            BigDecimal value = UiUtil.requiredAmount(amount, false);
            if (value == null) {
                return false;
            }
            String itemId = items.get(picker.selectedIndex()).item().id();
            String text = note.getText().toString().trim();
            io.execute(() -> {
                long expenseId = repo.addExpense(itemId, LocalDate.now(), value,
                        text.isEmpty() ? null : text);
                reload();
                runOnUiThread(() -> Snackbar.make(findViewById(R.id.root),
                                "Added " + UiUtil.money(value), Snackbar.LENGTH_LONG)
                        .setAction("UNDO", v -> runThenReload(() -> repo.deleteExpense(expenseId)))
                        .show());
            });
            return true;
        });
    }

    private void showAddItemDialog() {
        if (current == null) {
            return;
        }
        EditText name = UiUtil.nameField(this, "Name *", null);
        EditText quota = UiUtil.decimalField(this, "Monthly quota (₹) *", null);
        CheckBox dynamic = new com.google.android.material.checkbox.MaterialCheckBox(this);
        dynamic.setText("Dynamic (divide remaining budget across remaining days)");
        dynamic.setChecked(true);
        int sortOrder = current.items().size();

        UiUtil.showValidated(new QfDialog(this)
                .setTitle("Add budget item")
                .setView(form(name, quota, dynamic))
                .setPositiveButton("Add", null)
                .setNegativeButton("Cancel", null), () -> {
                    String label = UiUtil.requiredText(name);
                    BigDecimal value = UiUtil.requiredAmount(quota, true);
                    if (label == null || value == null) {
                        return false;
                    }
                    BudgetMode mode = dynamic.isChecked() ? BudgetMode.DYNAMIC : BudgetMode.FIXED;
                    runThenReload(() -> repo.addItem(label, value, mode, sortOrder));
                    return true;
                });
    }

    private void showEditItemDialog(BudgetItem item, int position) {
        EditText quota = UiUtil.decimalField(this, "Monthly quota (₹) *", item.monthlyQuotaInr().toPlainString());
        CheckBox dynamic = new com.google.android.material.checkbox.MaterialCheckBox(this);
        dynamic.setText("Dynamic (divide remaining budget across remaining days)");
        dynamic.setChecked(item.mode() == BudgetMode.DYNAMIC);

        UiUtil.showValidated(new QfDialog(this)
                .setTitle(item.name())
                .setView(form(quota, dynamic))
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Delete", (d, w) -> confirmDeleteItem(item)), () -> {
                    BigDecimal value = UiUtil.requiredAmount(quota, true);
                    if (value == null) {
                        return false;
                    }
                    BudgetItem updated = item.withMonthlyQuota(value)
                            .withMode(dynamic.isChecked() ? BudgetMode.DYNAMIC : BudgetMode.FIXED);
                    runThenReload(() -> repo.updateItem(updated, position));
                    return true;
                });
    }

    private void confirmDeleteItem(BudgetItem item) {
        new QfDialog(this)
                .setTitle("Delete " + item.name() + "?")
                .setMessage("This also deletes all payments recorded under it.")
                .setPositiveButton("Delete", (d, w) -> runThenReload(() -> repo.deleteItem(item.id())))
                .setNegativeButton("Keep", null)
                .show();
    }

    private void confirmDeleteExpense(ExpenseEntity e, String itemName) {
        new QfDialog(this)
                .setTitle("Delete payment?")
                .setMessage(UiUtil.money(e.amountInr) + " · " + itemName + " · " + e.date)
                .setPositiveButton("Delete", (d, w) -> runThenReload(() -> repo.deleteExpense(e.id)))
                .setNegativeButton("Keep", null)
                .show();
    }

    private void showEditExpenseDialog(ExpenseEntity e) {
        EditText amount = UiUtil.decimalField(this, "Amount (₹) *", e.amountInr.toPlainString());
        EditText note = UiUtil.noteField(this, "Note (optional)", e.note);
        LocalDate[] date = {e.date};
        Button dateButton = new com.google.android.material.button.MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        dateButton.setText(date[0].toString());
        dateButton.setOnClickListener(v -> new DatePickerDialog(this, (picker, y, m, d) -> {
            date[0] = LocalDate.of(y, m + 1, d);
            dateButton.setText(date[0].toString());
        }, date[0].getYear(), date[0].getMonthValue() - 1, date[0].getDayOfMonth()).show());

        UiUtil.showValidated(new QfDialog(this)
                .setTitle("Edit payment")
                .setView(form(amount, note, dateButton))
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null), () -> {
                    BigDecimal value = UiUtil.requiredAmount(amount, false);
                    if (value == null) {
                        return false;
                    }
                    String text = note.getText().toString().trim();
                    e.amountInr = value;
                    e.note = text.isEmpty() ? null : text;
                    e.date = date[0];
                    runThenReload(() -> repo.updateExpense(e));
                    return true;
                });
    }

    private void showIncomeDialog() {
        if (current == null) {
            return;
        }
        EditText field = UiUtil.decimalField(this, "Income (₹) *", current.incomeInr().toPlainString());
        YearMonth month = YearMonth.now();
        UiUtil.showValidated(new QfDialog(this)
                .setTitle("Income for " + month.getMonth().getDisplayName(
                        java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " " + month.getYear())
                .setMessage("Next months keep this income until you change it.")
                .setView(form(field))
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null), () -> {
                    BigDecimal value = UiUtil.requiredAmount(field, true);
                    if (value == null) {
                        return false;
                    }
                    runThenReload(() -> repo.setMonthIncome(month, value));
                    return true;
                });
    }

    private LinearLayout form(android.view.View... children) {
        return UiUtil.form(this, children);
    }
}
