package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param unallocatedInr income minus the sum of all monthly quotas (FIXED + DYNAMIC)
 * @param dailyQuotaInr  sum of per-item DYNAMIC daily quotas
 */
public record MonthSummary(
        int remainingDays,
        BigDecimal incomeInr,
        BigDecimal unallocatedInr,
        BigDecimal dailyQuotaInr,
        BigDecimal todayLeftInr,
        List<ItemQuota> items) {
}
