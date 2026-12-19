package com.quotaflow.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface SettingsDao {
    @Query("SELECT * FROM month_income WHERE yearMonth = :yearMonth")
    MonthIncomeEntity getMonthIncome(String yearMonth);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertMonthIncome(MonthIncomeEntity entity);

    @Query("SELECT * FROM month_income WHERE yearMonth < :yearMonth ORDER BY yearMonth DESC LIMIT 1")
    MonthIncomeEntity getLatestIncomeBefore(String yearMonth);

    @Query("DELETE FROM month_income WHERE yearMonth = :yearMonth")
    void clearMonthIncome(String yearMonth);

    @Query("SELECT * FROM month_income")
    List<MonthIncomeEntity> getAllMonthIncomes();

    @Query("DELETE FROM month_income")
    void deleteAllMonthIncomes();

    @Query("SELECT * FROM app_settings WHERE id = 1")
    AppSettingsEntity getSettings();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertSettings(AppSettingsEntity entity);
}
