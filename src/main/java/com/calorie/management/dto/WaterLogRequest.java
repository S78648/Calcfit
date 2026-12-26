package com.calorie.management.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record WaterLogRequest(
        @NotNull(message = "date is required")
        LocalDate date,

        @NotNull(message = "amountMl is required")
        @Min(value = 50, message = "must be at least 50 ml")
        @Max(value = 2000, message = "must be at most 2000 ml")
        Integer amountMl
) {}
