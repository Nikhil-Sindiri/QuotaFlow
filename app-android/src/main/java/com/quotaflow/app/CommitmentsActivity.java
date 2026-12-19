package com.quotaflow.app;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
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
import com.quotaflow.core.AssetPlan;
import com.quotaflow.core.Commitment;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Monthly asset plan: money left after the budget, split into recurring commitments and a buffer. */
public class CommitmentsActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<AssetPlan.Status> rows = new ArrayList<>();
    private BudgetRepository repo;
    private ArrayAdapter<AssetPlan.Status> adapter;
    private TextView summary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = new BudgetRepository(getApplicationContext());
        setContentView(R.layout.activity_commitments);
        UiUtil.applySystemBarInsets(findViewById(R.id.root));
        summary = findViewById(R.id.summary);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Assets · " + YearMonth.now());
        toolbar.setSubtitle("Tap a commitment to mark it paid");
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.commitments_menu);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_add_commitment) {
                showEditDialog(null);
                return true;
            }
            return false;
        });

        ListView list = findViewById(R.id.list);
        adapter = new ArrayAdapter<AssetPlan.Status>(this, android.R.layout.simple_list_item_2,
                android.R.id.text1, rows) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                AssetPlan.Status s = rows.get(position);
                int pad = UiUtil.dp(CommitmentsActivity.this, 16);
                v.setPadding(pad, pad / 2, pad, pad / 2);
                ((TextView) v.findViewById(android.R.id.text1))
                        .setText((s.isPaid() ? "✓ " : "○ ") + s.commitment().name());
                ((TextView) v.findViewById(android.R.id.text2)).setText(s.isPaid()
                        ? "Paid " + UiUtil.money(s.paidInr()) + " (planned " + UiUtil.money(s.commitment().plannedInr()) + ")"
                        : "Pending " + UiUtil.money(s.commitment().plannedInr()));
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

    private void showActions(AssetPlan.Status s, int position) {
        Commitment c = s.commitment();
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(c.name());
        if (s.isPaid()) {
            b.setPositiveButton("Mark unpaid", (d, w) -> io.execute(() -> {
                repo.unmarkCommitmentPaid(c.id(), YearMonth.now());
                load();
            }));
        } else {
            b.setPositiveButton("Mark paid", (d, w) -> showPaidDialog(c));
        }
        b.setNegativeButton("Delete", (d, w) -> confirmDelete(c))
                .setNeutralButton("Edit", (d, w) -> showEditDialog(new Object[]{c, position}))
                .show();
    }

    private void showPaidDialog(Commitment c) {
        EditText amount = UiUtil.decimalField(this, "Amount paid (₹)", c.plannedInr().toPlainString());
        new AlertDialog.Builder(this)
                .setTitle("Mark " + c.name() + " paid")
                .setView(form(amount))
                .setPositiveButton("Save", (d, w) -> {
                    BigDecimal value = UiUtil.parseAmount(amount.getText());
                    if (value == null || value.signum() == 0) {
                        Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    io.execute(() -> {
                        repo.markCommitmentPaid(c.id(), YearMonth.now(), value);
                        load();
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDelete(Commitment c) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + c.name() + "?")
                .setMessage("Its paid history is deleted too.")
                .setPositiveButton("Delete", (d, w) -> io.execute(() -> {
                    repo.deleteCommitment(c.id());
                    load();
                }))
                .setNegativeButton("Keep", null)
                .show();
    }

    /** @param existing null to add, or {Commitment, sortOrder} to edit */
    private void showEditDialog(Object[] existing) {
        Commitment c = existing == null ? null : (Commitment) existing[0];
        int sortOrder = existing == null ? rows.size() : (int) existing[1];
        EditText name = new EditText(this);
        name.setHint("Name (e.g. HDFC RD, Index SIP)");
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText planned = UiUtil.decimalField(this, "Planned per month (₹)",
                c == null ? null : c.plannedInr().toPlainString());
        if (c != null) {
            name.setText(c.name());
        }
        new AlertDialog.Builder(this)
                .setTitle(c == null ? "Add commitment" : "Edit commitment")
                .setView(form(name, planned))
                .setPositiveButton("Save", (d, w) -> {
                    String label = name.getText().toString().trim();
                    BigDecimal value = UiUtil.parseAmount(planned.getText());
                    if (label.isEmpty() || value == null) {
                        Toast.makeText(this, "Enter a name and a valid amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    io.execute(() -> {
                        if (c == null) {
                            repo.addCommitment(label, value, sortOrder);
                        } else {
                            repo.updateCommitment(new Commitment(c.id(), label, value), sortOrder);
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
        AssetPlan plan = repo.loadAssetPlan(LocalDate.now());
        runOnUiThread(() -> {
            rows.clear();
            rows.addAll(plan.commitments());
            adapter.notifyDataSetChanged();
            summary.setText("For assets (unallocated)  " + UiUtil.money(plan.unallocatedInr())
                    + "\nCommitted  " + UiUtil.money(plan.committedInr())
                    + "\nBuffer  " + UiUtil.money(plan.bufferInr())
                    + (plan.bufferInr().signum() < 0 ? "  (over-committed)" : "")
                    + "\n\nPaid this month  " + UiUtil.money(plan.paidInr())
                    + "\nStill pending  " + UiUtil.money(plan.pendingInr()));
        });
    }
}
