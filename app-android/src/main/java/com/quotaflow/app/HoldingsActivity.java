package com.quotaflow.app;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.quotaflow.app.data.BudgetRepository;
import com.quotaflow.core.AssetClass;
import com.quotaflow.core.Holding;
import com.quotaflow.core.NetWorth;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Manually tracked holdings (RD, FD, mutual funds, gold...) with net worth and asset mix. */
public class HoldingsActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<Holding> rows = new ArrayList<>();
    private BudgetRepository repo;
    private ArrayAdapter<Holding> adapter;
    private TextView summary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = new BudgetRepository(getApplicationContext());
        setContentView(R.layout.activity_commitments);
        UiUtil.applySystemBarInsets(findViewById(R.id.root));
        summary = findViewById(R.id.summary);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Holdings & net worth");
        toolbar.setSubtitle("Tap a holding to update its value");
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.holdings_menu);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_add_holding) {
                showEditDialog(null, rows.size());
                return true;
            }
            return false;
        });

        ListView list = findViewById(R.id.list);
        adapter = new ArrayAdapter<Holding>(this, android.R.layout.simple_list_item_2, android.R.id.text1, rows) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                Holding h = rows.get(position);
                int pad = UiUtil.dp(HoldingsActivity.this, 16);
                v.setPadding(pad, pad / 2, pad, pad / 2);
                ((TextView) v.findViewById(android.R.id.text1))
                        .setText(h.name() + " · " + UiUtil.money(h.currentInr()));
                BigDecimal gain = h.gainInr();
                ((TextView) v.findViewById(android.R.id.text2)).setText(label(h.assetClass())
                        + " · invested " + UiUtil.money(h.investedInr())
                        + " · " + (gain.signum() >= 0 ? "+" : "") + UiUtil.money(gain));
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> showActions(rows.get(position), position));
        io.execute(this::load);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private static String label(AssetClass c) {
        String s = c.name();
        return s.charAt(0) + s.substring(1).toLowerCase();
    }

    private void showActions(Holding h, int position) {
        new AlertDialog.Builder(this)
                .setTitle(h.name())
                .setPositiveButton("Update value", (d, w) -> showValueDialog(h, position))
                .setNeutralButton("Edit all", (d, w) -> showEditDialog(h, position))
                .setNegativeButton("Delete", (d, w) -> new AlertDialog.Builder(this)
                        .setTitle("Delete " + h.name() + "?")
                        .setPositiveButton("Delete", (d2, w2) -> io.execute(() -> {
                            repo.deleteHolding(h.id());
                            load();
                        }))
                        .setNegativeButton("Keep", null)
                        .show())
                .show();
    }

    private void showValueDialog(Holding h, int position) {
        EditText current = UiUtil.decimalField(this, "Current value (₹)", h.currentInr().toPlainString());
        new AlertDialog.Builder(this)
                .setTitle("Update " + h.name())
                .setView(form(current))
                .setPositiveButton("Save", (d, w) -> {
                    BigDecimal value = UiUtil.parseAmount(current.getText());
                    if (value == null) {
                        Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    io.execute(() -> {
                        repo.updateHolding(new Holding(h.id(), h.name(), h.assetClass(), h.investedInr(), value),
                                position);
                        load();
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** @param existing null to add a new holding */
    private void showEditDialog(Holding existing, int position) {
        EditText name = new EditText(this);
        name.setHint("Name (e.g. Nifty 50 fund, HDFC FD)");
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        Spinner type = new Spinner(this);
        List<String> labels = new ArrayList<>();
        for (AssetClass c : AssetClass.values()) {
            labels.add(label(c));
        }
        type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        EditText invested = UiUtil.decimalField(this, "Invested (₹)",
                existing == null ? null : existing.investedInr().toPlainString());
        EditText current = UiUtil.decimalField(this, "Current value (₹)",
                existing == null ? null : existing.currentInr().toPlainString());
        if (existing != null) {
            name.setText(existing.name());
            type.setSelection(existing.assetClass().ordinal());
        }
        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add holding" : "Edit holding")
                .setView(form(name, type, invested, current))
                .setPositiveButton("Save", (d, w) -> {
                    String label = name.getText().toString().trim();
                    BigDecimal inv = UiUtil.parseAmount(invested.getText());
                    BigDecimal cur = UiUtil.parseAmount(current.getText());
                    if (label.isEmpty() || inv == null || cur == null) {
                        Toast.makeText(this, "Enter a name and valid amounts", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    AssetClass assetClass = AssetClass.values()[type.getSelectedItemPosition()];
                    io.execute(() -> {
                        if (existing == null) {
                            repo.addHolding(label, assetClass, inv, cur, position);
                        } else {
                            repo.updateHolding(new Holding(existing.id(), label, assetClass, inv, cur), position);
                        }
                        load();
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private LinearLayout form(View... children) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtil.dp(this, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        for (View child : children) {
            box.addView(child);
        }
        return box;
    }

    private void load() {
        List<Holding> holdings = repo.loadHoldings();
        NetWorth n = com.quotaflow.core.NetWorthCalculator.compute(holdings);
        runOnUiThread(() -> {
            rows.clear();
            rows.addAll(holdings);
            adapter.notifyDataSetChanged();
            StringBuilder sb = new StringBuilder();
            sb.append("Net worth  ").append(UiUtil.money(n.currentInr()))
                    .append("\nInvested  ").append(UiUtil.money(n.investedInr()))
                    .append("\nGain  ").append(n.gainInr().signum() >= 0 ? "+" : "")
                    .append(UiUtil.money(n.gainInr())).append(" (")
                    .append(n.gainPercent().toPlainString()).append("%)");
            if (!n.mix().isEmpty()) {
                sb.append("\n\nMix: ");
                for (int i = 0; i < n.mix().size(); i++) {
                    NetWorth.ClassShare s = n.mix().get(i);
                    sb.append(i > 0 ? " · " : "").append(label(s.assetClass()))
                            .append(' ').append(s.percent().toPlainString()).append('%');
                }
            }
            summary.setText(sb);
        });
    }
}
