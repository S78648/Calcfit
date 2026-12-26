package com.calorie.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DailyFoodLogListResponse(
        LocalDate date,
        MacroTotals totals,
        /** Target active on {@code date} (historical snapshot when available, else current target). */
        UserTargetResponse dailyTarget,
        List<FoodLogResponse> entries
) {
    public record MacroTotals(
            BigDecimal caloriesKcal,
            BigDecimal proteinG,
            BigDecimal carbsG,
            BigDecimal fatG,
            BigDecimal fiberG
    ) {}
}
