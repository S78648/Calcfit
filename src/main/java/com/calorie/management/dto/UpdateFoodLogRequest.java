package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Update quantity and/or mealType of an existing food log entry (macros are recomputed server-side). */
public record UpdateFoodLogRequest(
        @NotNull(message = "mealType is required")
        MealTypeEnum mealType,

        @NotNull(message = "quantity is required")
        @DecimalMin(value = "0.01", message = "must be greater than 0")
        @DecimalMax(value = "100.00", message = "must be at most 100 servings")
        BigDecimal quantity
) {}
