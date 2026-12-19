package com.quotaflow.app.data;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

@Database(
        entities = {
                BudgetItemEntity.class,
                ExpenseEntity.class,
                MonthIncomeEntity.class,
                AppSettingsEntity.class
        },
        version = 1,
        exportSchema = false)
@TypeConverters(Converters.class)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase instance;

    public abstract BudgetItemDao budgetItemDao();

    public abstract ExpenseDao expenseDao();

    public abstract SettingsDao settingsDao();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(), AppDatabase.class, "quotaflow.db").build();
                }
            }
        }
        return instance;
    }
}
