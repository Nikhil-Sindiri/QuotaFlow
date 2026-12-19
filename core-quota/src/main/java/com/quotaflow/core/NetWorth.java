package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param gainPercent gain / invested * 100, rounded to 2 places; zero when nothing is invested
 * @param mix         one entry per asset class that holds value, largest first
 */
public record NetWorth(BigDecimal investedInr, BigDecimal currentInr, BigDecimal gainInr,
                       BigDecimal gainPercent, List<ClassShare> mix) {

    /** @param percent share of total current value, 0-100 with 1 decimal place */
    public record ClassShare(AssetClass assetClass, BigDecimal currentInr, BigDecimal percent) {
    }
}
