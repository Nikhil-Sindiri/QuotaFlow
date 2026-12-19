package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;
import com.quotaflow.core.BudgetItem;
import com.quotaflow.core.BudgetMode;
import java.math.BigDecimal;

@Entity(tableName = "budget_items")
public class BudgetItemEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    @NonNull
    public String name = "";
    @NonNull
    public BigDecimal monthlyQuotaInr = BigDecimal.ZERO;
    @NonNull
    public String mode = BudgetMode.DYNAMIC.name();
    public int sortOrder;
    /** Unused leftover from an earlier build (DB v5); kept so those installs migrate without data loss. */
    public boolean penalizeOverspend;

    public static BudgetItemEntity from(BudgetItem item, int sortOrder) {
        BudgetItemEntity e = new BudgetItemEntity();
        e.id = item.id();
        e.name = item.name();
        e.monthlyQuotaInr = item.monthlyQuotaInr();
        e.mode = item.mode().name();
        e.sortOrder = sortOrder;
        return e;
    }

    public BudgetItem toCore() {
        return new BudgetItem(id, name, monthlyQuotaInr, BudgetMode.valueOf(mode));
    }
}
