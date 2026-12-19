package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;
import com.quotaflow.core.Commitment;
import java.math.BigDecimal;

@Entity(tableName = "commitments")
public class CommitmentEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    @NonNull
    public String name = "";
    @NonNull
    public BigDecimal plannedInr = BigDecimal.ZERO;
    public int sortOrder;

    public static CommitmentEntity from(Commitment c, int sortOrder) {
        CommitmentEntity e = new CommitmentEntity();
        e.id = c.id();
        e.name = c.name();
        e.plannedInr = c.plannedInr();
        e.sortOrder = sortOrder;
        return e;
    }

    public Commitment toCore() {
        return new Commitment(id, name, plannedInr);
    }
}
