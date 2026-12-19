package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;
import java.math.BigDecimal;

/** Income override for one month, keyed by ISO year-month such as "2026-12". */
@Entity(tableName = "month_income")
public class MonthIncomeEntity {
    @PrimaryKey
    @NonNull
    public String yearMonth = "";
    @NonNull
    public BigDecimal incomeInr = BigDecimal.ZERO;

    public static MonthIncomeEntity create(String yearMonth, BigDecimal incomeInr) {
        MonthIncomeEntity e = new MonthIncomeEntity();
        e.yearMonth = yearMonth;
        e.incomeInr = incomeInr;
        return e;
    }
}
