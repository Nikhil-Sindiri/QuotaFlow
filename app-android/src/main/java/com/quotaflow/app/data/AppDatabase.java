package com.quotaflow.app.data;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(
        entities = {
                BudgetItemEntity.class,
                ExpenseEntity.class,
                MonthIncomeEntity.class,
                AppSettingsEntity.class,
                PenaltyEntity.class
        },
        version = 6,
        exportSchema = false)
@TypeConverters(Converters.class)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase instance;

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `holdings` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, "
                    + "`assetClass` TEXT NOT NULL, `investedInr` TEXT NOT NULL, `currentInr` TEXT NOT NULL, "
                    + "`sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        }
    };

    static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `budget_items` ADD COLUMN `penalizeOverspend` INTEGER NOT NULL DEFAULT 0");
        }
    };

    /** Adds per-month "penalise next month" markers. */
    static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `penalties` (`itemId` TEXT NOT NULL, `month` TEXT NOT NULL, "
                    + "PRIMARY KEY(`itemId`, `month`))");
        }
    };

    /** Drops the removed assets, commitments and holdings features' tables. */
    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("DROP TABLE IF EXISTS `commitment_payments`");
            db.execSQL("DROP TABLE IF EXISTS `commitments`");
            db.execSQL("DROP TABLE IF EXISTS `holdings`");
        }
    };

    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `commitments` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, "
                    + "`plannedInr` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))");
            db.execSQL("CREATE TABLE IF NOT EXISTS `commitment_payments` (`commitmentId` TEXT NOT NULL, "
                    + "`month` TEXT NOT NULL, `amountInr` TEXT NOT NULL, PRIMARY KEY(`commitmentId`, `month`), "
                    + "FOREIGN KEY(`commitmentId`) REFERENCES `commitments`(`id`) "
                    + "ON UPDATE NO ACTION ON DELETE CASCADE)");
        }
    };

    public abstract BudgetItemDao budgetItemDao();

    public abstract ExpenseDao expenseDao();

    public abstract SettingsDao settingsDao();

    public abstract PenaltyDao penaltyDao();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(), AppDatabase.class, "quotaflow.db")
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                            .build();
                }
            }
        }
        return instance;
    }
}
