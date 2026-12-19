package com.quotaflow.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class NetWorthCalculator {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private NetWorthCalculator() {
    }

    public static NetWorth compute(List<Holding> holdings) {
        BigDecimal invested = BigDecimal.ZERO;
        BigDecimal current = BigDecimal.ZERO;
        Map<AssetClass, BigDecimal> byClass = new EnumMap<>(AssetClass.class);
        for (Holding h : holdings) {
            invested = invested.add(h.investedInr());
            current = current.add(h.currentInr());
            byClass.merge(h.assetClass(), h.currentInr(), BigDecimal::add);
        }
        BigDecimal gain = current.subtract(invested);
        BigDecimal gainPercent = invested.signum() == 0
                ? BigDecimal.ZERO
                : gain.multiply(HUNDRED).divide(invested, 2, RoundingMode.HALF_EVEN);

        List<NetWorth.ClassShare> mix = new ArrayList<>();
        for (Map.Entry<AssetClass, BigDecimal> e : byClass.entrySet()) {
            if (e.getValue().signum() <= 0) {
                continue;
            }
            BigDecimal percent = e.getValue().multiply(HUNDRED).divide(current, 1, RoundingMode.HALF_EVEN);
            mix.add(new NetWorth.ClassShare(e.getKey(), e.getValue(), percent));
        }
        mix.sort(Comparator.comparing(NetWorth.ClassShare::currentInr).reversed());
        return new NetWorth(invested, current, gain, gainPercent, List.copyOf(mix));
    }
}
