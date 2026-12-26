package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LogRecipeRequest(
        @NotNull(message = "mealType is required")
        MealTypeEnum mealType,

        @NotNull(message = "date is required")
        LocalDate date,

        @NotNull(message = "servings is required")
        @DecimalMin(value = "0.25", message = "must be at least 0.25")
        @DecimalMax(value = "20.00", message = "must be at most 20")
        BigDecimal servings
) {}
