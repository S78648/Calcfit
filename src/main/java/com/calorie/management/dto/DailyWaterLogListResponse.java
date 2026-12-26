package com.calorie.management.dto;

import java.time.LocalDate;
import java.util.List;

public record DailyWaterLogListResponse(
        LocalDate date,
        int totalMl,
        List<WaterLogResponse> entries
) {}
