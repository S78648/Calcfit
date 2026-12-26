package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record RecipeResponse(
        UUID id,
        String name,
        MealTypeEnum mealType,
        Integer prepTimeMinutes,
        Integer cookTimeMinutes,
        Integer servings,
        String difficulty,
        List<String> dietaryTags,
        MacroPerServing perServing,
        List<RecipeIngredientResponse> ingredients,
        List<String> steps,
        LocalDateTime createdAt
) {
    public record MacroPerServing(
            BigDecimal caloriesKcal,
            BigDecimal proteinG,
            BigDecimal carbsG,
            BigDecimal fatG,
            BigDecimal fiberG
    ) {}

    public record RecipeIngredientResponse(
            UUID foodItemId,
            String name,
            BigDecimal servings,
            BigDecimal referenceQuantity,
            String referenceUnit,
            BigDecimal caloriesKcal
    ) {}
}
