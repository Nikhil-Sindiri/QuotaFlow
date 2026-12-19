package com.quotaflow.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface BudgetItemDao {
    @Query("SELECT * FROM budget_items ORDER BY sortOrder, name")
    List<BudgetItemEntity> getAll();

    @Query("SELECT COUNT(*) FROM budget_items")
    int count();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(BudgetItemEntity item);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<BudgetItemEntity> items);

    /** Cascades to all expenses. */
    @Query("DELETE FROM budget_items")
    void deleteAll();
}
