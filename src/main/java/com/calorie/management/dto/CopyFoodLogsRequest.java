package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Copies logged meals from sourceDate into targetDate.
 * When mealType is null, copies all meals from sourceDate.
 */
public record CopyFoodLogsRequest(
        @NotNull(message = "sourceDate is required")
        LocalDate sourceDate,

        @NotNull(message = "targetDate is required")
        LocalDate targetDate,

        MealTypeEnum mealType
) {}
