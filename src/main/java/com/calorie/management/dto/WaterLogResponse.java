package com.calorie.management.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record WaterLogResponse(
        Long id,
        LocalDate date,
        int amountMl,
        LocalDateTime createdAt
) {}
