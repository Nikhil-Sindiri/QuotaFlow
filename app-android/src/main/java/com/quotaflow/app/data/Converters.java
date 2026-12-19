package com.quotaflow.app.data;

import androidx.room.TypeConverter;
import java.math.BigDecimal;
import java.time.LocalDate;

public class Converters {
    @TypeConverter
    public static String fromBigDecimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    @TypeConverter
    public static BigDecimal toBigDecimal(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    // ISO-8601 strings sort chronologically, so range queries on date work as text comparisons.
    @TypeConverter
    public static String fromLocalDate(LocalDate value) {
        return value == null ? null : value.toString();
    }

    @TypeConverter
    public static LocalDate toLocalDate(String value) {
        return value == null ? null : LocalDate.parse(value);
    }
}
