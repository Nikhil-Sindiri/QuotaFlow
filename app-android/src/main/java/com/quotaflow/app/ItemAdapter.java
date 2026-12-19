package com.quotaflow.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.quotaflow.core.BudgetMode;
import com.quotaflow.core.ItemQuota;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.Holder> {
    interface OnItemClick {
        void onClick(ItemQuota quota, int position);
    }

    private final List<ItemQuota> data = new ArrayList<>();
    private final OnItemClick listener;

    ItemAdapter(OnItemClick listener) {
        this.listener = listener;
    }

    void submit(List<ItemQuota> items) {
        data.clear();
        data.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ItemQuota q = data.get(position);
        boolean dynamic = q.item().mode() == BudgetMode.DYNAMIC;
        int onSurface = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorOnSurface);
        int muted = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorOnSurfaceVariant);
        int error = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorError);
        int primary = MaterialColors.getColor(h.itemView, com.google.android.material.R.attr.colorPrimary);

        h.name.setText(q.item().name() + (dynamic ? "" : "  · fixed"));
        if (dynamic) {
            h.detail.setText("Spent " + UiUtil.money(q.spentInMonthInr())
                    + " of " + UiUtil.money(q.item().monthlyQuotaInr())
                    + " · left " + UiUtil.money(q.remainingInr()));
            h.daily.setText(UiUtil.money(q.dailyQuotaInr()) + "/day");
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
            h.progress.setIndicatorColor(q.isOverspent() ? error : primary);
            h.progress.setProgressCompat(percent, false);
        }
        h.itemView.setOnClickListener(v -> listener.onClick(q, h.getBindingAdapterPosition()));
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView detail;
        final TextView daily;
        final LinearProgressIndicator progress;

        Holder(View v) {
            super(v);
            name = v.findViewById(R.id.itemName);
            detail = v.findViewById(R.id.itemDetail);
            daily = v.findViewById(R.id.itemDaily);
            progress = v.findViewById(R.id.itemProgress);
        }
    }
}
