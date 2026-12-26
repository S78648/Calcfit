package com.calorie.management.dto;

import com.calorie.management.enums.CreatedByEnum;
import com.calorie.management.enums.MealTypeEnum;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DietPlanResponse(
        UUID id,
        LocalDate date,
        BigDecimal calorieTarget,
        BigDecimal plannedCaloriesKcal,
        CreatedByEnum createdBy,
        List<DietPlanMealResponse> meals
) {
    public record DietPlanMealResponse(
            UUID id,
            MealTypeEnum mealType,
            UUID foodItemId,
            String name,
            BigDecimal suggestedQuantity,
            BigDecimal referenceQuantity,
            String referenceUnit,
            BigDecimal caloriesKcal,
            BigDecimal proteinG,
            BigDecimal carbsG,
            BigDecimal fatG,
            BigDecimal fiberG
    ) {}
}
