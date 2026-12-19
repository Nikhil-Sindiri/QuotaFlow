package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param unallocatedInr income minus all budget quotas, i.e. the money meant for assets
 * @param committedInr   sum of planned commitments
 * @param bufferInr      unallocated - committed; negative when over-committed
 * @param paidInr        actually paid towards commitments this month
 * @param pendingInr     planned amount of commitments not yet marked paid
 */
public record AssetPlan(
        BigDecimal unallocatedInr,
        BigDecimal committedInr,
        BigDecimal bufferInr,
        BigDecimal paidInr,
        BigDecimal pendingInr,
        List<Status> commitments) {

    /** @param paidInr null when not yet paid this month */
    public record Status(Commitment commitment, BigDecimal paidInr) {
        public boolean isPaid() {
            return paidInr != null;
        }
    }
}
