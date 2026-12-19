package com.quotaflow.app;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.quotaflow.app.data.BudgetRepository;
import com.quotaflow.app.data.ExpenseEntity;
import com.quotaflow.core.BudgetItem;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lists this month's expenses; long-press a row to delete it. */
public class ExpensesActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Map<String, String> itemNames = new HashMap<>();
    private final List<ExpenseEntity> rows = new ArrayList<>();
    private BudgetRepository repo;
    private ArrayAdapter<ExpenseEntity> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Expenses · " + YearMonth.now());
        repo = new BudgetRepository(getApplicationContext());

        setContentView(R.layout.activity_expenses);
        UiUtil.applySystemBarInsets(findViewById(R.id.root));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Expenses · " + YearMonth.now());
        toolbar.setSubtitle("Tap a payment to undo it");
        toolbar.setNavigationOnClickListener(v -> finish());
        ListView list = findViewById(R.id.list);
        adapter = new ArrayAdapter<ExpenseEntity>(this, android.R.layout.simple_list_item_2, android.R.id.text1, rows) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                ExpenseEntity e = rows.get(position);
                String name = itemNames.getOrDefault(e.itemId, e.itemId);
                ((TextView) v.findViewById(android.R.id.text1)).setText(UiUtil.money(e.amountInr) + " · " + name);
                ((TextView) v.findViewById(android.R.id.text2))
                        .setText(e.date + (e.note == null ? "" : " · " + e.note));
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            ExpenseEntity e = rows.get(position);
            new AlertDialog.Builder(this)
                    .setTitle("Undo this payment?")
                    .setMessage(UiUtil.money(e.amountInr) + " · "
                            + itemNames.getOrDefault(e.itemId, e.itemId) + " · " + e.date)
                    .setPositiveButton("Undo payment", (d, w) -> io.execute(() -> {
                        repo.deleteExpense(e.id);
                        load();
                    }))
                    .setNegativeButton("Keep", null)
                    .show();
        });
        io.execute(this::load);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private void load() {
        Map<String, String> names = new HashMap<>();
        for (BudgetItem item : repo.loadItems()) {
            names.put(item.id(), item.name());
        }
        List<ExpenseEntity> loaded = repo.expenseEntities(YearMonth.now());
        runOnUiThread(() -> {
            itemNames.clear();
            itemNames.putAll(names);
            rows.clear();
            rows.addAll(loaded);
            adapter.notifyDataSetChanged();
        });
    }
}
