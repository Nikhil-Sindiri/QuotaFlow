package com.quotaflow.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StarterCategoriesTest {
    @Test
    void idsAreUniqueAndQuotasStartAtZero() {
        List<BudgetItem> items = SeedData.starterCategories();
        Set<String> ids = new HashSet<>();
        for (BudgetItem i : items) {
            assertTrue(ids.add(i.id()));
            assertEquals(0, i.monthlyQuotaInr().signum());
        }
        assertTrue(items.stream().anyMatch(i -> i.mode() == BudgetMode.FIXED));
        assertTrue(items.stream().anyMatch(i -> i.mode() == BudgetMode.DYNAMIC));
    }
}
