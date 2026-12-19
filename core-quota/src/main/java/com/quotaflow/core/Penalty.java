package com.quotaflow.core;

import java.time.YearMonth;
import java.util.Objects;

/** The user chose to deduct {@code itemId}'s overspend in {@code month} from the following month. */
public record Penalty(String itemId, YearMonth month) {
    public Penalty {
        Objects.requireNonNull(itemId);
        Objects.requireNonNull(month);
    }
}
