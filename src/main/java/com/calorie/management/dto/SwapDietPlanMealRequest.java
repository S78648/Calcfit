package com.calorie.management.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record SwapDietPlanMealRequest(
        @NotNull(message = "foodItemId is required")
        UUID foodItemId,

        @DecimalMin(value = "0.25", message = "must be at least 0.25")
        @DecimalMax(value = "10.00", message = "must be at most 10")
        BigDecimal suggestedQuantity
) {}
