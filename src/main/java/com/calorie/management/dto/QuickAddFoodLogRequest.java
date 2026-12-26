package com.calorie.management.dto;

import com.calorie.management.enums.MealTypeEnum;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record QuickAddFoodLogRequest(
        @NotBlank(message = "name is required")
        @Size(max = 255, message = "must be at most 255 characters")
        String name,

        @NotNull(message = "mealType is required")
        MealTypeEnum mealType,

        @NotNull(message = "date is required")
        LocalDate date,

        @NotNull(message = "caloriesKcal is required")
        @DecimalMin(value = "0.00", message = "must be 0 or greater")
        @DecimalMax(value = "10000.00", message = "must be at most 10000 kcal")
        BigDecimal caloriesKcal,

        @DecimalMin(value = "0.00", message = "must be 0 or greater")
        @DecimalMax(value = "1000.00", message = "must be at most 1000g")
        BigDecimal proteinG,

        @DecimalMin(value = "0.00", message = "must be 0 or greater")
        @DecimalMax(value = "1000.00", message = "must be at most 1000g")
        BigDecimal carbsG,

        @DecimalMin(value = "0.00", message = "must be 0 or greater")
        @DecimalMax(value = "1000.00", message = "must be at most 1000g")
        BigDecimal fatG,

        @DecimalMin(value = "0.00", message = "must be 0 or greater")
        @DecimalMax(value = "500.00", message = "must be at most 500g")
        BigDecimal fiberG
) {}
