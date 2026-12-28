package com.calorie.management.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Per-serving food item returned by GET /food-items and GET /food-items/{id}.
 * Logging with quantity = 1.0 records exactly these macro values (1 serving).
 */
public record FoodItemResponse(
        UUID id,
        String name,
        BigDecimal servingSize,
        BigDecimal referenceQuantity,
        String referenceUnit,
        BigDecimal caloriesKcal,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        BigDecimal fiberG,
        boolean isCustom
) {}
