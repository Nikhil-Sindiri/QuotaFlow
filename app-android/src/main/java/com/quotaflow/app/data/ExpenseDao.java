package com.quotaflow.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.time.LocalDate;
import java.util.List;

@Dao
public interface ExpenseDao {
    @Insert
    long insert(ExpenseEntity expense);

    @Update
    void update(ExpenseEntity expense);

    @Insert
    void insertAll(List<ExpenseEntity> expenses);

    @Query("SELECT * FROM expenses ORDER BY date, id")
    List<ExpenseEntity> getAll();

    @Query("DELETE FROM expenses")
    void deleteAll();

    @Query("DELETE FROM expenses WHERE id = :id")
    void deleteById(long id);

    @Query("SELECT * FROM expenses WHERE itemId = :itemId ORDER BY date DESC, id DESC LIMIT :limit")
    List<ExpenseEntity> recentForItem(String itemId, int limit);

    /** Inclusive start, exclusive end. */
    @Query("SELECT * FROM expenses WHERE date >= :start AND date < :endExclusive ORDER BY date DESC, id DESC")
    List<ExpenseEntity> inRange(LocalDate start, LocalDate endExclusive);
}
