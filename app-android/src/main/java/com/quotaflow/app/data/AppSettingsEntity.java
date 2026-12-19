package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;
import java.math.BigDecimal;

/** Single-row table (id is always 1) holding the global default income. */
@Entity(tableName = "app_settings")
public class AppSettingsEntity {
    public static final int SINGLETON_ID = 1;

    @PrimaryKey
    public int id = SINGLETON_ID;
    @NonNull
    public BigDecimal defaultIncomeInr = BigDecimal.ZERO;

    public static AppSettingsEntity create(BigDecimal defaultIncomeInr) {
        AppSettingsEntity e = new AppSettingsEntity();
        e.defaultIncomeInr = defaultIncomeInr;
        return e;
    }
}
