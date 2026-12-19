package com.quotaflow.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface PenaltyDao {
    @Query("SELECT * FROM penalties")
    List<PenaltyEntity> getAll();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(PenaltyEntity penalty);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertAll(List<PenaltyEntity> penalties);

    @Query("DELETE FROM penalties WHERE itemId = :itemId AND month = :month")
    void delete(String itemId, String month);

    @Query("DELETE FROM penalties WHERE itemId = :itemId")
    void deleteForItem(String itemId);

    @Query("DELETE FROM penalties")
    void deleteAll();
}
