package com.quotaflow.app.data;

import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;
import java.util.List;

@Dao
public interface CommitmentDao {
    @Query("SELECT * FROM commitments ORDER BY sortOrder, name")
    List<CommitmentEntity> getAll();

    @Upsert
    void upsert(CommitmentEntity commitment);

    @Upsert
    void upsertAll(List<CommitmentEntity> commitments);

    /** Cascades to the commitment's payments. */
    @Query("DELETE FROM commitments WHERE id = :id")
    void deleteById(String id);

    /** Cascades to all payments. */
    @Query("DELETE FROM commitments")
    void deleteAll();

    @Query("SELECT * FROM commitment_payments")
    List<CommitmentPaymentEntity> getAllPayments();

    @Upsert
    void upsertPayment(CommitmentPaymentEntity payment);

    @Upsert
    void upsertPayments(List<CommitmentPaymentEntity> payments);

    @Query("DELETE FROM commitment_payments WHERE commitmentId = :commitmentId AND month = :month")
    void deletePayment(String commitmentId, String month);
}
