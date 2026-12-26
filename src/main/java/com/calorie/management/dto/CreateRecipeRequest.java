package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateRecipeRequest(
        @NotBlank(message = "name is required")
        @Size(max = 255, message = "must be at most 255 characters")
        String name,

        MealTypeEnum mealType,

        @Min(value = 0, message = "must be 0 or greater")
        @Max(value = 600, message = "must be at most 600 minutes")
        Integer prepTimeMinutes,

        @Min(value = 0, message = "must be 0 or greater")
        @Max(value = 600, message = "must be at most 600 minutes")
        Integer cookTimeMinutes,

        @NotNull(message = "servings is required")
        @Min(value = 1, message = "must be at least 1")
        @Max(value = 50, message = "must be at most 50")
        Integer servings,

        @Pattern(regexp = "EASY|MEDIUM|HARD", message = "must be EASY, MEDIUM, or HARD")
        String difficulty,

        @Size(max = 10, message = "at most 10 tags allowed")
        List<String> dietaryTags,

        @NotEmpty(message = "at least one ingredient is required")
        @Valid
        List<IngredientInput> ingredients,

        List<@Size(max = 2000) String> steps
) {
    public record IngredientInput(
            @NotNull(message = "foodItemId is required")
            UUID foodItemId,

            @NotNull(message = "servings is required")
            @DecimalMin(value = "0.05", message = "must be at least 0.05")
            @DecimalMax(value = "100.00", message = "must be at most 100")
            BigDecimal servings
    ) {}
}
