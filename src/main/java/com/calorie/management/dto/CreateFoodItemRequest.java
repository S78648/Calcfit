package com.calorie.management.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Creates a reusable private custom food item scoped to the authenticated user.
 */
public record CreateFoodItemRequest(
        @NotBlank(message = "name is required")
        @Size(max = 255, message = "name must be at most 255 characters")
        String name,

        @DecimalMin(value = "0.01", message = "referenceQuantity must be greater than 0")
        @DecimalMax(value = "10000", message = "referenceQuantity must be at most 10000")
        BigDecimal referenceQuantity,

        @Size(max = 40, message = "referenceUnit must be at most 40 characters")
        String referenceUnit,

        @NotNull(message = "caloriesKcal is required")
        @DecimalMin(value = "0", message = "caloriesKcal must be >= 0")
        @DecimalMax(value = "10000", message = "caloriesKcal must be <= 10000")
        BigDecimal caloriesKcal,

        @DecimalMin(value = "0", message = "proteinG must be >= 0")
        @DecimalMax(value = "1000", message = "proteinG must be <= 1000")
        BigDecimal proteinG,

        @DecimalMin(value = "0", message = "carbsG must be >= 0")
        @DecimalMax(value = "1000", message = "carbsG must be <= 1000")
        BigDecimal carbsG,

        @DecimalMin(value = "0", message = "fatG must be >= 0")
        @DecimalMax(value = "1000", message = "fatG must be <= 1000")
        BigDecimal fatG,

        @DecimalMin(value = "0", message = "fiberG must be >= 0")
        @DecimalMax(value = "500", message = "fiberG must be <= 500")
        BigDecimal fiberG
) {}
