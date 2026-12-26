package com.calorie.management.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record MealSwapOptionResponse(
        UUID foodItemId,
        String name,
        BigDecimal suggestedQuantity,
        BigDecimal referenceQuantity,
        String referenceUnit,
        BigDecimal caloriesKcal,
        BigDecimal kcalDiff,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        BigDecimal fiberG
) {}
