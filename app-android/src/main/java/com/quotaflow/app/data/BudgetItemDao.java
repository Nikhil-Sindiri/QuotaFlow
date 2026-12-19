package com.quotaflow.app.data;

import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;
import java.util.List;

@Dao
public interface BudgetItemDao {
    @Query("SELECT * FROM budget_items ORDER BY sortOrder, name")
    List<BudgetItemEntity> getAll();

    @Query("SELECT COUNT(*) FROM budget_items")
    int count();

    /** @Upsert updates in place; REPLACE would delete the row and cascade-delete its expenses. */
    @Upsert
    void upsert(BudgetItemEntity item);

    @Upsert
    void upsertAll(List<BudgetItemEntity> items);

    /** Cascades to the item's expenses. */
    @Query("DELETE FROM budget_items WHERE id = :id")
    void deleteById(String id);

    /** Cascades to all expenses. */
    @Query("DELETE FROM budget_items")
    void deleteAll();
}
