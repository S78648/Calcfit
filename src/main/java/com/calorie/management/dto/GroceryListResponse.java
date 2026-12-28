package com.calorie.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record GroceryListResponse(
        LocalDate fromDate,
        LocalDate toDate,
        int days,
        int totalItems,
        List<GroceryItem> items
) {
    public record GroceryItem(
            UUID foodItemId,
            String name,
            BigDecimal totalServings,
            BigDecimal referenceQuantity,
            String referenceUnit,
            BigDecimal totalAmount,
            int occurrences,
            BigDecimal totalCaloriesKcal
    ) {}
}
