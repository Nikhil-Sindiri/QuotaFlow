package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import java.math.BigDecimal;

/** At most one row per commitment per month ("yyyy-MM"). */
@Entity(
        tableName = "commitment_payments",
        primaryKeys = {"commitmentId", "month"},
        foreignKeys = @ForeignKey(
                entity = CommitmentEntity.class,
                parentColumns = "id",
                childColumns = "commitmentId",
                onDelete = ForeignKey.CASCADE))
public class CommitmentPaymentEntity {
    @NonNull
    public String commitmentId = "";
    @NonNull
    public String month = "";
    @NonNull
    public BigDecimal amountInr = BigDecimal.ZERO;

    public static CommitmentPaymentEntity create(String commitmentId, String month, BigDecimal amountInr) {
        CommitmentPaymentEntity e = new CommitmentPaymentEntity();
        e.commitmentId = commitmentId;
        e.month = month;
        e.amountInr = amountInr;
        return e;
    }
}
