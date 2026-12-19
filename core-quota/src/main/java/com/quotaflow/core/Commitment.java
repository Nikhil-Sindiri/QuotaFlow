package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.Objects;

/** A recurring monthly transfer to assets (RD, SIP, ...), kept separate from the daily quota. */
public record Commitment(String id, String name, BigDecimal plannedInr) {
    public Commitment {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(plannedInr);
    }
}
