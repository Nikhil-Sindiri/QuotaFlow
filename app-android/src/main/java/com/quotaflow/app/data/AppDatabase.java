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
                CommitmentEntity.class,
                CommitmentPaymentEntity.class,
                HoldingEntity.class
        },
        version = 3,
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

    public abstract CommitmentDao commitmentDao();

    public abstract HoldingDao holdingDao();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(), AppDatabase.class, "quotaflow.db")
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                            .build();
                }
            }
        }
        return instance;
    }
}
