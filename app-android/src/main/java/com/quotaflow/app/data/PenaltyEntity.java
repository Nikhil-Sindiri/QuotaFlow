package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;

/** Overspend of {@code itemId} in ISO year-month {@code month} is deducted from the next month. */
@Entity(tableName = "penalties", primaryKeys = {"itemId", "month"})
public class PenaltyEntity {
    @NonNull
    public String itemId = "";
    @NonNull
    public String month = "";

    public static PenaltyEntity create(String itemId, String month) {
        PenaltyEntity e = new PenaltyEntity();
        e.itemId = itemId;
        e.month = month;
        return e;
    }
}
