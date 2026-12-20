package com.quotaflow.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.quotaflow.app.data.ExpenseEntity;
import com.quotaflow.core.BudgetMode;
import com.quotaflow.core.ItemQuota;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.Holder> {
    interface OnItemClick {
        void onClick(ItemQuota quota, int position);
    }

    interface OnExpenseClick {
        void onClick(ExpenseEntity expense, String itemName);
    }

    private final List<ItemQuota> data = new ArrayList<>();
    private BudgetMode filter;
    private boolean readOnly;
    // Each row is an index into data, so edit positions stay stable under a filter.
    private final List<Object> rows = new ArrayList<>();
    private final Map<String, List<ExpenseEntity>> recent = new java.util.HashMap<>();
    private final Set<String> expanded = new HashSet<>();
    private final OnItemClick listener;
    private final OnExpenseClick expenseListener;
    private final OnExpenseClick deleteListener;
    private final OnPenalizeToggle penalizeListener;

    interface OnPenalizeToggle {
        void onToggle(ItemQuota quota, boolean penalize);
    }

    ItemAdapter(OnItemClick listener, OnExpenseClick expenseListener, OnExpenseClick deleteListener,
                OnPenalizeToggle penalizeListener) {
        this.penalizeListener = penalizeListener;
        this.listener = listener;
        this.expenseListener = expenseListener;
        this.deleteListener = deleteListener;
    }

    private final java.util.Map<String, Integer> shown = new java.util.HashMap<>();

    /** Forget what was shown so every bar fills from empty again the next time it is on screen. */
    void replayBars() {
        shown.clear();
    }

    void submit(List<ItemQuota> items, Map<String, List<ExpenseEntity>> recentExpenses) {
        data.clear();
        data.addAll(items);
        recent.clear();
        recent.putAll(recentExpenses);
        rebuildRows();
    }

    void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
        expanded.clear();
    }

    void setFilter(BudgetMode filter) {
        this.filter = filter;
        rebuildRows();
    }

    private void rebuildRows() {
        rows.clear();
        for (BudgetMode mode : new BudgetMode[] {BudgetMode.FIXED, BudgetMode.DYNAMIC}) {
            for (int i = 0; i < data.size(); i++) {
                BudgetMode m = data.get(i).item().mode();
                if (m == mode && (filter == null || filter == m)) {
                    rows.add(i);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false);
        Springs.squish(v);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        int dataIndex = (Integer) rows.get(position);
        ItemQuota q = data.get(dataIndex);
        boolean dynamic = q.item().mode() == BudgetMode.DYNAMIC;
        int onSurface = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorOnSurface);
        int muted = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorOnSurfaceVariant);
        int error = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorError);
        int primary = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorPrimary);

        h.name.setText(q.item().name() + (dynamic ? "" : "  · fixed"));
        if (dynamic) {
            h.detail.setText("Spent " + UiUtil.money(q.spentInMonthInr())
                    + " of " + UiUtil.money(q.item().monthlyQuotaInr())
                    + " · left " + UiUtil.money(q.remainingInr())
                    + (q.carriedOverInr().signum() > 0
                            ? "\nIncludes " + UiUtil.money(q.carriedOverInr()) + " overspend carried from earlier months"
                            : ""));
            h.daily.setText(readOnly ? "" : UiUtil.money(q.dailyQuotaInr()) + "/day");
        } else {
            h.detail.setText("Fixed monthly payment · not part of the daily quota");
            h.daily.setText(UiUtil.money(q.item().monthlyQuotaInr()) + "/mo");
        }
        h.detail.setTextColor(dynamic && q.isOverspent() ? error : muted);
        h.daily.setTextColor(dynamic && q.dailyQuotaInr().signum() < 0 ? error : onSurface);

        h.progress.setVisibility(dynamic ? View.VISIBLE : View.GONE);
        if (dynamic) {
            BigDecimal quota = q.item().monthlyQuotaInr();
            int percent = quota.signum() == 0
                    ? (q.spentInMonthInr().signum() > 0 ? 100 : 0)
                    : q.spentInMonthInr().multiply(BigDecimal.valueOf(100))
                            .divide(quota, 0, RoundingMode.HALF_UP).min(BigDecimal.valueOf(100)).intValue();
            float used = quota.signum() == 0 ? (percent > 0 ? 1f : 0f) : percent / 100f;
            int tone = UiUtil.statusColor(h.itemView.getContext(), q.isOverspent() ? 1f : used);
            h.progress.setIndicatorColor(tone);
            h.progress.setTrackColor(androidx.core.graphics.ColorUtils.setAlphaComponent(tone, 45));
            String id = q.item().id();
            Integer before = shown.get(id);
            BarAnimator.fill(h.progress, before == null ? 0 : before, percent, before == null,
                    () -> shown.put(id, percent));
        }
        // The tile grows to offer the penalty only while it applies (or to undo one already set).
        boolean offer = !readOnly && dynamic && (q.isOverspent() || q.penalizedThisMonth());
        h.penalize.setVisibility(offer ? View.VISIBLE : View.GONE);
        h.penalize.setText(q.penalizedThisMonth()
                ? "Penalising next month · tap to undo" : "Penalise next month");
        h.penalize.setOnClickListener(v -> penalizeListener.onToggle(q, !q.penalizedThisMonth()));
        if (readOnly) {
            h.itemView.setOnClickListener(null);
            h.itemView.setClickable(false);
        } else {
            h.itemView.setOnClickListener(v -> listener.onClick(q, dataIndex));
        }

        // Fixed items have no payments to show.
        h.toggle.setVisibility(dynamic ? View.VISIBLE : View.GONE);
        boolean open = dynamic && expanded.contains(q.item().id());
        h.toggle.setText(open ? "▴" : "▾");
        h.toggle.setOnClickListener(v -> {
            if (!expanded.remove(q.item().id())) {
                expanded.add(q.item().id());
            }
            notifyItemChanged(h.getBindingAdapterPosition());
        });
        h.history.setVisibility(open ? View.VISIBLE : View.GONE);
        h.history.removeAllViews();
        if (open) {
            bindHistory(h, q, muted);
        }
    }

    private void bindHistory(Holder h, ItemQuota q, int muted) {
        android.content.Context ctx = h.itemView.getContext();
        List<ExpenseEntity> expenses = recent.get(q.item().id());
        TextView title = new TextView(ctx);
        title.setText(expenses == null || expenses.isEmpty() ? "No payments yet"
                : readOnly ? "Payments this month" : "Last payments · tap to edit, − to delete");
        title.setTextColor(muted);
        title.setTextSize(12);
        title.setPadding(0, UiUtil.dp(ctx, 10), 0, UiUtil.dp(ctx, 2));
        h.history.addView(title);
        if (expenses == null) {
            return;
        }
        for (ExpenseEntity e : expenses) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            if (!readOnly) {
                row.setOnClickListener(v -> expenseListener.onClick(e, q.item().name()));
            }

            TextView text = new TextView(ctx);
            text.setText(UiUtil.money(e.amountInr) + " · " + e.date
                    + (e.note == null || e.note.isEmpty() ? "" : " · " + e.note));
            text.setTextSize(14);
            text.setPadding(0, UiUtil.dp(ctx, 8), 0, UiUtil.dp(ctx, 8));
            row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView minus = new TextView(ctx);
            minus.setText("−");
            minus.setTextSize(22);
            minus.setGravity(android.view.Gravity.CENTER);
            minus.setTextColor(MaterialColors.getColor(h.itemView,
                    com.google.android.material.R.attr.colorError));
            minus.setContentDescription("Delete payment");
            minus.setMinWidth(UiUtil.dp(ctx, 40));
            minus.setMinHeight(UiUtil.dp(ctx, 40));
            android.util.TypedValue tv = new android.util.TypedValue();
            ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true);
            minus.setBackgroundResource(tv.resourceId);
            minus.setOnClickListener(v -> deleteListener.onClick(e, q.item().name()));
            if (!readOnly) {
                row.addView(minus);
            }
            h.history.addView(row);
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView detail;
        final TextView daily;
        final LinearProgressIndicator progress;
        final TextView toggle;
        final com.google.android.material.button.MaterialButton penalize;
        final LinearLayout history;

        Holder(View v) {
            super(v);
            name = v.findViewById(R.id.itemName);
            detail = v.findViewById(R.id.itemDetail);
            daily = v.findViewById(R.id.itemDaily);
            progress = v.findViewById(R.id.itemProgress);
            toggle = v.findViewById(R.id.itemToggle);
            penalize = v.findViewById(R.id.itemPenalize);
            history = v.findViewById(R.id.itemHistory);
        }
    }
}
