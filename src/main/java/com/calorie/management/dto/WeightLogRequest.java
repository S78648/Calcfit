package com.calorie.management.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record WeightLogRequest(
        @NotNull(message = "date is required")
        LocalDate date,

        @NotNull(message = "weightKg is required")
        @DecimalMin(value = "20.00", message = "must be at least 20 kg")
        @DecimalMax(value = "500.00", message = "must be at most 500 kg")
        BigDecimal weightKg,

        @Size(max = 255, message = "must be at most 255 characters")
        String note
) {}
