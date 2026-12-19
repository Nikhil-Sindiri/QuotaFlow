package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.Objects;

/** A manually tracked asset: what you put in and what it is worth now. */
public record Holding(String id, String name, AssetClass assetClass, BigDecimal investedInr, BigDecimal currentInr) {
    public Holding {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(assetClass);
        Objects.requireNonNull(investedInr);
        Objects.requireNonNull(currentInr);
    }

    public BigDecimal gainInr() {
        return currentInr.subtract(investedInr);
    }
}
