package com.quotaflow.core;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AssetPlanner {
    private AssetPlanner() {
    }

    /** Payments from other months are ignored. */
    public static AssetPlan plan(BigDecimal unallocatedInr, List<Commitment> commitments,
                                 List<CommitmentPayment> payments, YearMonth month) {
        Map<String, BigDecimal> paidById = new HashMap<>();
        for (CommitmentPayment p : payments) {
            if (p.month().equals(month)) {
                paidById.merge(p.commitmentId(), p.amountInr(), BigDecimal::add);
            }
        }
        BigDecimal committed = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        List<AssetPlan.Status> statuses = new ArrayList<>();
        for (Commitment c : commitments) {
            BigDecimal amount = paidById.get(c.id());
            committed = committed.add(c.plannedInr());
            if (amount == null) {
                pending = pending.add(c.plannedInr());
            } else {
                paid = paid.add(amount);
            }
            statuses.add(new AssetPlan.Status(c, amount));
        }
        return new AssetPlan(unallocatedInr, committed, unallocatedInr.subtract(committed),
                paid, pending, List.copyOf(statuses));
    }
}
