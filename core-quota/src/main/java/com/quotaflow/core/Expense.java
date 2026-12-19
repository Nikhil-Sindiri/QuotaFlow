package com.quotaflow.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record Expense(String itemId, LocalDate date, BigDecimal amountInr) {
    public Expense {
        Objects.requireNonNull(itemId);
        Objects.requireNonNull(date);
        Objects.requireNonNull(amountInr);
    }
}
