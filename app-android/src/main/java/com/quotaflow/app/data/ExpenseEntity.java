package com.quotaflow.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;
import com.quotaflow.core.Expense;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity(
        tableName = "expenses",
        foreignKeys = @ForeignKey(
                entity = BudgetItemEntity.class,
                parentColumns = "id",
                childColumns = "itemId",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("itemId"), @Index("date")})
public class ExpenseEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String itemId = "";
    @NonNull
    public LocalDate date = LocalDate.now();
    @NonNull
    public BigDecimal amountInr = BigDecimal.ZERO;
    public String note;

    public static ExpenseEntity create(String itemId, LocalDate date, BigDecimal amountInr, String note) {
        ExpenseEntity e = new ExpenseEntity();
        e.itemId = itemId;
        e.date = date;
        e.amountInr = amountInr;
        e.note = note;
        return e;
    }

    public Expense toCore() {
        return new Expense(itemId, date, amountInr);
    }
}
