package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Request body for POST /food-logs.
 * Client never sends macros: the server computes and snapshots them from the food item.
 * {@code quantity} is a serving multiplier (1.0 = 1 serving / reference_quantity).
 */
public record CreateFoodLogRequest(
        @NotNull(message = "foodItemId is required")
        UUID foodItemId,

        @NotNull(message = "mealType is required")
        MealTypeEnum mealType,

        @NotNull(message = "quantity is required")
        @DecimalMin(value = "0.01", message = "must be greater than 0")
        @DecimalMax(value = "100.00", message = "must be at most 100 servings")
        BigDecimal quantity,

        @NotNull(message = "date is required")
        LocalDate date
) {}
