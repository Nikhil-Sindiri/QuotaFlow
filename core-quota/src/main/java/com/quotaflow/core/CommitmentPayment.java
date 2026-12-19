package com.quotaflow.core;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/** The amount actually paid towards a commitment in one month. */
public record CommitmentPayment(String commitmentId, YearMonth month, BigDecimal amountInr) {
    public CommitmentPayment {
        Objects.requireNonNull(commitmentId);
        Objects.requireNonNull(month);
        Objects.requireNonNull(amountInr);
    }
}
