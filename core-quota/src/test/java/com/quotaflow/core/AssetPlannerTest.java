package com.quotaflow.core;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AssetPlannerTest {
    private static final YearMonth DEC = YearMonth.of(2026, 12);
    private static final Commitment RD = new Commitment("rd", "RD", new BigDecimal("50000"));
    private static final Commitment SIP = new Commitment("sip", "SIP", new BigDecimal("32000"));

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void bufferIsUnallocatedMinusCommitted() {
        AssetPlan p = AssetPlanner.plan(bd("84790"), List.of(RD, SIP), List.of(), DEC);
        assertEquals(0, bd("82000").compareTo(p.committedInr()));
        assertEquals(0, bd("2790").compareTo(p.bufferInr()));
        assertEquals(0, bd("82000").compareTo(p.pendingInr()));
        assertEquals(0, p.paidInr().signum());
    }

    @Test
    void paidCommitmentMovesFromPendingToPaid() {
        var pay = new CommitmentPayment("rd", DEC, bd("50000"));
        AssetPlan p = AssetPlanner.plan(bd("84790"), List.of(RD, SIP), List.of(pay), DEC);
        assertEquals(0, bd("50000").compareTo(p.paidInr()));
        assertEquals(0, bd("32000").compareTo(p.pendingInr()));
        assertTrue(p.commitments().get(0).isPaid());
        assertFalse(p.commitments().get(1).isPaid());
    }

    @Test
    void paymentsFromOtherMonthsAreIgnored() {
        var old = new CommitmentPayment("rd", YearMonth.of(2026, 11), bd("50000"));
        AssetPlan p = AssetPlanner.plan(bd("84790"), List.of(RD), List.of(old), DEC);
        assertFalse(p.commitments().get(0).isPaid());
    }

    @Test
    void overCommittingGivesNegativeBuffer() {
        AssetPlan p = AssetPlanner.plan(bd("60000"), List.of(RD, SIP), List.of(), DEC);
        assertEquals(0, bd("-22000").compareTo(p.bufferInr()));
    }

    @Test
    void actualPaidAmountMayDifferFromPlanned() {
        var pay = new CommitmentPayment("sip", DEC, bd("35000"));
        AssetPlan p = AssetPlanner.plan(bd("84790"), List.of(SIP), List.of(pay), DEC);
        assertEquals(0, bd("35000").compareTo(p.paidInr()));
        assertEquals(0, p.pendingInr().signum());
    }

    @Test
    void backupRoundTripKeepsCommitmentsAndPayments() {
        BackupData data = new BackupData(bd("133822"), Map.of(), SeedData.defaultItems(), List.of(),
                List.of(RD), List.of(new CommitmentPayment("rd", DEC, bd("50000"))));
        BackupData back = BackupCodec.fromJson(BackupCodec.toJson(data));
        assertEquals(1, back.commitments().size());
        assertEquals("RD", back.commitments().get(0).name());
        assertEquals(DEC, back.commitmentPayments().get(0).month());
    }

    @Test
    void oldBackupsWithoutCommitmentsStillImport() {
        BackupData old = new BackupData(bd("1"), Map.of(), SeedData.defaultItems(), List.of());
        String json = BackupCodec.toJson(old).replaceAll("(?s),\\s*\"commitments\".*\\}\\s*$", "\n}");
        BackupData back = BackupCodec.fromJson(json);
        assertTrue(back.commitments().isEmpty());
    }

    @Test
    void paymentForUnknownCommitmentIsRejected() {
        BackupData bad = new BackupData(bd("1"), Map.of(), SeedData.defaultItems(), List.of(),
                List.of(RD), List.of(new CommitmentPayment("ghost", DEC, bd("1"))));
        assertThrows(BackupFormatException.class, () -> BackupCodec.fromJson(BackupCodec.toJson(bad)));
    }
}
