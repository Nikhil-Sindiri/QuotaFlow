package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;
import com.quotaflow.core.AssetClass;
import com.quotaflow.core.Holding;
import java.math.BigDecimal;

@Entity(tableName = "holdings")
public class HoldingEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    @NonNull
    public String name = "";
    @NonNull
    public String assetClass = AssetClass.OTHER.name();
    @NonNull
    public BigDecimal investedInr = BigDecimal.ZERO;
    @NonNull
    public BigDecimal currentInr = BigDecimal.ZERO;
    public int sortOrder;

    public static HoldingEntity from(Holding h, int sortOrder) {
        HoldingEntity e = new HoldingEntity();
        e.id = h.id();
        e.name = h.name();
        e.assetClass = h.assetClass().name();
        e.investedInr = h.investedInr();
        e.currentInr = h.currentInr();
        e.sortOrder = sortOrder;
        return e;
    }

    public Holding toCore() {
        return new Holding(id, name, AssetClass.valueOf(assetClass), investedInr, currentInr);
    }
}
