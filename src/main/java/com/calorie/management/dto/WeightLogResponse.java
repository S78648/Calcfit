package com.calorie.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record WeightLogResponse(
        Long id,
        LocalDate date,
        BigDecimal weightKg,
        String note,
        LocalDateTime updatedAt
) {}
