package com.quotaflow.app;

import android.app.DatePickerDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.quotaflow.app.data.BudgetRepository;
import com.quotaflow.app.data.ExpenseEntity;
import com.quotaflow.core.BudgetItem;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** This month's payments grouped by category; tap a payment to edit or delete it. */
public class ExpensesActivity extends AppCompatActivity {
    private static final class Header {
        final String name;
        final BigDecimal total;
        final int count;

        Header(String name, BigDecimal total, int count) {
            this.name = name;
            this.total = total;
            this.count = count;
        }
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<Object> rows = new ArrayList<>();
    private final Map<String, String> itemNames = new HashMap<>();
    private BudgetRepository repo;
    private ArrayAdapter<Object> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = new BudgetRepository(getApplicationContext());

        setContentView(R.layout.activity_expenses);
        UiUtil.applySystemBarInsets(findViewById(R.id.root));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("History · " + YearMonth.now());
        toolbar.setSubtitle("Tap a payment to edit or delete it");
        toolbar.setNavigationOnClickListener(v -> finish());
        ListView list = findViewById(R.id.list);
        adapter = new ArrayAdapter<Object>(this, android.R.layout.simple_list_item_2, android.R.id.text1, rows) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                TextView title = v.findViewById(android.R.id.text1);
                TextView sub = v.findViewById(android.R.id.text2);
                Object row = rows.get(position);
                int pad = UiUtil.dp(ExpensesActivity.this, 16);
                int small = UiUtil.dp(ExpensesActivity.this, 4);
                if (row instanceof Header) {
                    Header h = (Header) row;
                    title.setText(h.name + " · " + UiUtil.money(h.total));
                    title.setTypeface(null, Typeface.BOLD);
                    sub.setText(h.count + (h.count == 1 ? " payment" : " payments"));
                    v.setPadding(pad, pad, pad, small);
                } else {
                    ExpenseEntity e = (ExpenseEntity) row;
                    title.setText(UiUtil.money(e.amountInr));
                    title.setTypeface(null, Typeface.NORMAL);
                    sub.setText(e.date + (e.note == null || e.note.isEmpty() ? "" : " · " + e.note));
                    v.setPadding(pad * 2, small, pad, small);
                }
                return v;
            }

            @Override
            public boolean isEnabled(int position) {
                return rows.get(position) instanceof ExpenseEntity;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Object row = rows.get(position);
            if (row instanceof ExpenseEntity) {
                showActions((ExpenseEntity) row);
            }
        });
        io.execute(this::load);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private void showActions(ExpenseEntity e) {
        String name = itemNames.getOrDefault(e.itemId, e.itemId);
        new AlertDialog.Builder(this)
                .setTitle(UiUtil.money(e.amountInr) + " · " + name)
                .setMessage(e.date.toString())
                .setPositiveButton("Edit", (d, w) -> showEditDialog(e))
                .setNegativeButton("Delete", (d, w) -> io.execute(() -> {
                    repo.deleteExpense(e.id);
                    load();
                }))
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void showEditDialog(ExpenseEntity e) {
        EditText amount = UiUtil.decimalField(this, "Amount (₹)", e.amountInr.toPlainString());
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

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtil.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(amount);
        box.addView(note);
        box.addView(dateButton);

        new AlertDialog.Builder(this)
                .setTitle("Edit payment")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    BigDecimal value = UiUtil.parseAmount(amount.getText());
                    if (value == null || value.signum() == 0) {
                        Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String text = note.getText().toString().trim();
                    e.amountInr = value;
                    e.note = text.isEmpty() ? null : text;
                    e.date = date[0];
                    io.execute(() -> {
                        repo.updateExpense(e);
                        load();
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void load() {
        Map<String, String> names = new HashMap<>();
        Map<String, List<ExpenseEntity>> grouped = new LinkedHashMap<>();
        for (BudgetItem item : repo.loadItems()) {
            names.put(item.id(), item.name());
            grouped.put(item.id(), new ArrayList<>());
        }
        for (ExpenseEntity e : repo.expenseEntities(YearMonth.now())) {
            List<ExpenseEntity> bucket = grouped.get(e.itemId);
            if (bucket != null) {
                bucket.add(e);
            }
        }
        List<Object> built = new ArrayList<>();
        for (Map.Entry<String, List<ExpenseEntity>> entry : grouped.entrySet()) {
            List<ExpenseEntity> bucket = entry.getValue();
            if (bucket.isEmpty()) {
                continue;
            }
            BigDecimal total = BigDecimal.ZERO;
            for (ExpenseEntity e : bucket) {
                total = total.add(e.amountInr);
            }
            built.add(new Header(names.get(entry.getKey()), total, bucket.size()));
            built.addAll(bucket);
        }
        runOnUiThread(() -> {
            itemNames.clear();
            itemNames.putAll(names);
            rows.clear();
            rows.addAll(built);
            adapter.notifyDataSetChanged();
        });
    }
}
