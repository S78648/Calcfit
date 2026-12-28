package com.calorie.management.dto;

public record CopyFoodLogsResponse(
        int copiedCount,
        DailyFoodLogListResponse targetDay
) {}
