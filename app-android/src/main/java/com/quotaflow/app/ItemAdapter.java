package com.quotaflow.app;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.quotaflow.core.BudgetMode;
import com.quotaflow.core.ItemQuota;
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
        int normal = h.name.getCurrentTextColor();
        h.name.setText(q.item().name() + (dynamic ? "" : "  (fixed)"));
        h.detail.setText("Spent " + UiUtil.money(q.spentInMonthInr())
                + " of " + UiUtil.money(q.item().monthlyQuotaInr())
                + " · left " + UiUtil.money(q.remainingInr()));
        h.daily.setText(dynamic ? UiUtil.money(q.dailyQuotaInr()) + "/day" : "—");
        h.detail.setTextColor(q.isOverspent() ? Color.RED : Color.GRAY);
        h.daily.setTextColor(dynamic && q.dailyQuotaInr().signum() < 0 ? Color.RED : normal);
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

        Holder(View v) {
            super(v);
            name = v.findViewById(R.id.itemName);
            detail = v.findViewById(R.id.itemDetail);
            daily = v.findViewById(R.id.itemDaily);
        }
    }
}
