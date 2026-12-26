package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record FoodLogResponse(
        Long id,
        LocalDate date,
        MealTypeEnum mealType,
        boolean isQuickAdd,
        UUID foodItemId,
        String foodName,
        BigDecimal quantity,
        BigDecimal referenceQuantity,
        String referenceUnit,
        BigDecimal caloriesKcal,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        BigDecimal fiberG,
        LocalDateTime createdAt
) {}
