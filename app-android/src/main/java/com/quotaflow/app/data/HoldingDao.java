package com.quotaflow.app.data;

import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;
import java.util.List;

@Dao
public interface HoldingDao {
    @Query("SELECT * FROM holdings ORDER BY sortOrder, name")
    List<HoldingEntity> getAll();

    @Upsert
    void upsert(HoldingEntity holding);

    @Upsert
    void upsertAll(List<HoldingEntity> holdings);

    @Query("DELETE FROM holdings WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM holdings")
    void deleteAll();
}
