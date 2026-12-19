package com.quotaflow.app;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import android.view.Menu;
import android.view.MenuItem;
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
    private TextView monthLabel;
    private TextView daily;
    private TextView todayLeft;
    private TextView meta;
    private TextView split;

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
        daily = findViewById(R.id.daily);
        todayLeft = findViewById(R.id.todayLeft);
        meta = findViewById(R.id.meta);
        split = findViewById(R.id.split);
        repo = new BudgetRepository(getApplicationContext());

        adapter = new ItemAdapter((q, position) -> showEditItemDialog(q.item(), position),
                this::showExpenseActions);
        RecyclerView list = findViewById(R.id.items);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        findViewById(R.id.addExpense).setOnClickListener(v -> showAddExpenseDialog());
        findViewById(R.id.addItem).setOnClickListener(v -> showAddItemDialog());

        io.execute(this::reload);
    }

    @Override
    protected void onResume() {
        super.onResume();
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
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_assets) {
            startActivity(new Intent(this, CommitmentsActivity.class));
        } else if (id == R.id.action_holdings) {
            startActivity(new Intent(this, HoldingsActivity.class));
        } else if (id == R.id.action_stats) {
            startActivity(new Intent(this, StatsActivity.class));
        } else if (id == R.id.action_month_income) {
            showIncomeDialog(true);
        } else if (id == R.id.action_default_income) {
            showIncomeDialog(false);
        } else if (id == R.id.action_export) {
            exportLauncher.launch("quotaflow-backup-" + LocalDate.now() + ".json");
        } else if (id == R.id.action_import) {
            new AlertDialog.Builder(this)
                    .setTitle("Import backup")
                    .setMessage("This replaces ALL current data with the backup file.")
                    .setPositiveButton("Choose file",
                            (d, w) -> importLauncher.launch(new String[]{"application/json", "text/plain"}))
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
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
        LocalDate today = LocalDate.now();
        MonthSummary s = repo.loadSummary(today);
        Map<String, List<ExpenseEntity>> recent = repo.loadRecentExpenses(5);
        runOnUiThread(() -> {
            render(today, s, recent);
            if (setup) {
                showSetupDialog();
            }
        });
    }

    private void render(LocalDate today, MonthSummary s, Map<String, List<ExpenseEntity>> recent) {
        current = s;
        monthLabel.setText(YearMonth.from(today) + " · " + s.remainingDays() + " days left (incl. today)");
        daily.setText("Daily quota " + UiUtil.money(s.dailyQuotaInr()));
        todayLeft.setText("Left today " + UiUtil.money(s.todayLeftInr()));
        BigDecimal fixed = BigDecimal.ZERO;
        BigDecimal dynamic = BigDecimal.ZERO;
        for (ItemQuota q : s.items()) {
            if (q.item().mode() == BudgetMode.FIXED) {
                fixed = fixed.add(q.item().monthlyQuotaInr());
            } else {
                dynamic = dynamic.add(q.item().monthlyQuotaInr());
            }
        }
        split.setText("Fixed " + UiUtil.money(fixed) + "/mo · Dynamic " + UiUtil.money(dynamic) + "/mo");
        meta.setText("Income " + UiUtil.money(s.incomeInr())
                + " · unallocated " + UiUtil.money(s.unallocatedInr()));
        adapter.submit(s.items(), recent);
        if (s.items().isEmpty()) {
            split.setText("No budget items yet. Tap "+ Add budget item" below.");
        }
    }

    private void showSetupDialog() {
        if (setupShowing) {
            return;
        }
        setupShowing = true;
        EditText income = UiUtil.decimalField(this, "Monthly take-home income (₹)", null);
        new AlertDialog.Builder(this)
                .setTitle("Welcome! Let's set up")
                .setMessage("Enter your monthly income. You can change it any time, and per month too.")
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
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        EditText amount = UiUtil.decimalField(this, "Amount (₹) *", null);
        EditText note = new EditText(this);
        note.setHint("Note (optional)");

        LinearLayout box = form(spinner, amount, note);
        UiUtil.showValidated(new AlertDialog.Builder(this)
                .setTitle("Add expense")
                .setMessage("* required")
                .setView(box)
                .setPositiveButton("Add", null)
                .setNegativeButton("Cancel", null), () -> {
                    BigDecimal value = UiUtil.requiredAmount(amount, false);
                    if (value == null) {
                        return false;
                    }
                    String itemId = items.get(spinner.getSelectedItemPosition()).item().id();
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
        EditText name = new EditText(this);
        name.setHint("Name *");
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText quota = UiUtil.decimalField(this, "Monthly quota (₹) *", null);
        CheckBox dynamic = new CheckBox(this);
        dynamic.setText("Dynamic (divide remaining budget across remaining days)");
        dynamic.setChecked(true);
        int sortOrder = current.items().size();

        UiUtil.showValidated(new AlertDialog.Builder(this)
                .setTitle("Add budget item")
                .setMessage("* required")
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
        CheckBox dynamic = new CheckBox(this);
        dynamic.setText("Dynamic (divide remaining budget across remaining days)");
        dynamic.setChecked(item.mode() == BudgetMode.DYNAMIC);

        UiUtil.showValidated(new AlertDialog.Builder(this)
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
        new AlertDialog.Builder(this)
                .setTitle("Delete " + item.name() + "?")
                .setMessage("This also deletes all payments recorded under it.")
                .setPositiveButton("Delete", (d, w) -> runThenReload(() -> repo.deleteItem(item.id())))
                .setNegativeButton("Keep", null)
                .show();
    }

    private void showExpenseActions(ExpenseEntity e, String itemName) {
        new AlertDialog.Builder(this)
                .setTitle(UiUtil.money(e.amountInr) + " · " + itemName)
                .setMessage(e.date.toString())
                .setPositiveButton("Edit", (d, w) -> showEditExpenseDialog(e))
                .setNegativeButton("Delete", (d, w) -> runThenReload(() -> repo.deleteExpense(e.id)))
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void showEditExpenseDialog(ExpenseEntity e) {
        EditText amount = UiUtil.decimalField(this, "Amount (₹) *", e.amountInr.toPlainString());
        EditText note = new EditText(this);
        note.setHint("Note (optional)");
        note.setText(e.note == null ? "" : e.note);
        LocalDate[] date = {e.date};
        Button dateButton = new Button(this);
        dateButton.setText(date[0].toString());
        dateButton.setOnClickListener(v -> new DatePickerDialog(this, (picker, y, m, d) -> {
            date[0] = LocalDate.of(y, m + 1, d);
            dateButton.setText(date[0].toString());
        }, date[0].getYear(), date[0].getMonthValue() - 1, date[0].getDayOfMonth()).show());

        UiUtil.showValidated(new AlertDialog.Builder(this)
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

    private void showIncomeDialog(boolean forThisMonth) {
        if (current == null) {
            return;
        }
        EditText field = UiUtil.decimalField(this, "Income (₹) *", current.incomeInr().toPlainString());
        YearMonth month = YearMonth.now();
        UiUtil.showValidated(new AlertDialog.Builder(this)
                .setTitle(forThisMonth ? "Income for " + month : "Default monthly income")
                .setView(form(field))
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null), () -> {
                    BigDecimal value = UiUtil.requiredAmount(field, true);
                    if (value == null) {
                        return false;
                    }
                    runThenReload(() -> {
                        if (forThisMonth) {
                            repo.setMonthIncome(month, value);
                        } else {
                            repo.setDefaultIncome(value);
                        }
                    });
                    return true;
                });
    }

    private LinearLayout form(android.view.View... children) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtil.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        for (android.view.View child : children) {
            box.addView(child);
        }
        return box;
    }
}
