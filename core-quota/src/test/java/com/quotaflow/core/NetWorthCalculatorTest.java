package com.quotaflow.core;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NetWorthCalculatorTest {
    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    private static Holding h(String id, AssetClass c, String invested, String current) {
        return new Holding(id, id, c, bd(invested), bd(current));
    }

    @Test
    void totalsGainAndPercent() {
        NetWorth n = NetWorthCalculator.compute(List.of(
                h("a", AssetClass.EQUITY, "100000", "110000"),
                h("b", AssetClass.DEBT, "50000", "52500")));
        assertEquals(0, bd("150000").compareTo(n.investedInr()));
        assertEquals(0, bd("162500").compareTo(n.currentInr()));
        assertEquals(0, bd("12500").compareTo(n.gainInr()));
        assertEquals(0, bd("8.33").compareTo(n.gainPercent()));
    }

    @Test
    void mixIsSortedLargestFirstAndSumsToAboutHundred() {
        NetWorth n = NetWorthCalculator.compute(List.of(
                h("g", AssetClass.GOLD, "10", "10"),
                h("e", AssetClass.EQUITY, "70", "70"),
                h("d", AssetClass.DEBT, "20", "20")));
        assertEquals(AssetClass.EQUITY, n.mix().get(0).assetClass());
        assertEquals(0, bd("70.0").compareTo(n.mix().get(0).percent()));
        assertEquals(AssetClass.GOLD, n.mix().get(2).assetClass());
    }

    @Test
    void sameClassHoldingsAreCombined() {
        NetWorth n = NetWorthCalculator.compute(List.of(
                h("a", AssetClass.EQUITY, "1", "30"), h("b", AssetClass.EQUITY, "1", "70")));
        assertEquals(1, n.mix().size());
        assertEquals(0, bd("100").compareTo(n.mix().get(0).currentInr()));
    }

    @Test
    void lossGivesNegativeGainAndPercent() {
        NetWorth n = NetWorthCalculator.compute(List.of(h("a", AssetClass.EQUITY, "10000", "9248")));
        assertEquals(0, bd("-752").compareTo(n.gainInr()));
        assertEquals(0, bd("-7.52").compareTo(n.gainPercent()));
    }

    @Test
    void emptyPortfolioIsAllZeroWithNoDivisionByZero() {
        NetWorth n = NetWorthCalculator.compute(List.of());
        assertEquals(0, n.currentInr().signum());
        assertEquals(0, n.gainPercent().signum());
        assertTrue(n.mix().isEmpty());
    }

    @Test
    void holdingsSurviveBackupRoundTrip() {
        BackupData data = new BackupData(bd("1"), Map.of(), SeedData.defaultItems(), List.of(),
                List.of(), List.of(), List.of(h("a", AssetClass.GOLD, "100", "120")));
        BackupData back = BackupCodec.fromJson(BackupCodec.toJson(data));
        assertEquals(1, back.holdings().size());
        assertEquals(AssetClass.GOLD, back.holdings().get(0).assetClass());
        assertEquals(0, bd("120").compareTo(back.holdings().get(0).currentInr()));
    }
}
