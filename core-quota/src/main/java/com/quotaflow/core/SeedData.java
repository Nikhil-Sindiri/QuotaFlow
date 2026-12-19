package com.quotaflow.core;

import java.math.BigDecimal;
import java.util.List;

public final class SeedData {
    public static final BigDecimal DEFAULT_MONTHLY_INCOME_INR = new BigDecimal("133822");

    private SeedData() {
    }

    public static List<BudgetItem> defaultItems() {
        return List.of(
                item("rent", "PG Rent", 18000, BudgetMode.FIXED),
                item("subs", "Subscriptions", 872, BudgetMode.FIXED),
                item("elec", "Electricity", 1200, BudgetMode.DYNAMIC),
                item("protein", "Protein", 3600, BudgetMode.DYNAMIC),
                item("misc", "Daily Misc", 6000, BudgetMode.DYNAMIC),
                item("dining", "Weekend Dining", 5000, BudgetMode.DYNAMIC),
                item("shopping", "Shopping", 4000, BudgetMode.DYNAMIC),
                item("travel", "Travel / Home Visits", 3500, BudgetMode.DYNAMIC),
                item("transport", "Transport", 3200, BudgetMode.DYNAMIC),
                item("grooming", "Grooming & Skincare", 1500, BudgetMode.DYNAMIC),
                item("gym", "Gym / Fitness", 1460, BudgetMode.DYNAMIC),
                item("movies", "Movies", 700, BudgetMode.DYNAMIC));
    }

    private static BudgetItem item(String id, String name, long inr, BudgetMode mode) {
        return new BudgetItem(id, name, BigDecimal.valueOf(inr), mode);
    }
}
