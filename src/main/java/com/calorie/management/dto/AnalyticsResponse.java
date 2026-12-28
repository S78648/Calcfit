package com.calorie.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AnalyticsResponse(
        int days,
        LocalDate fromDate,
        LocalDate toDate,
        int loggedDays,
        int currentStreakDays,
        int longestStreakDays,
        int onTargetDays,
        BigDecimal adherencePct,
        BigDecimal avgCaloriesKcal,
        BigDecimal avgProteinG,
        BigDecimal avgCarbsG,
        BigDecimal avgFatG,
        BigDecimal avgFiberG,
        BigDecimal avgWaterMl,
        BigDecimal targetCaloriesKcal,
        BigDecimal targetProteinG,
        BigDecimal targetCarbsG,
        BigDecimal targetFatG,
        BigDecimal targetFiberG,
        BigDecimal targetWaterMl,
        BigDecimal weeklyWeightRateKg,
        List<DailyPoint> daily
) {
    public record DailyPoint(
            LocalDate date,
            BigDecimal caloriesKcal,
            BigDecimal targetCaloriesKcal,
            BigDecimal proteinG,
            BigDecimal carbsG,
            BigDecimal fatG,
            BigDecimal waterMl,
            boolean logged,
            boolean onTarget
    ) {}
}
