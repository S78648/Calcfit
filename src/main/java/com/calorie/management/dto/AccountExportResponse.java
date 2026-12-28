package com.calorie.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Full portable GDPR/user data export returned by GET /users/me/export.
 */
public record AccountExportResponse(
        LocalDateTime exportedAt,
        UserExport user,
        UserProfileResponse profile,
        List<FoodLogExport> foodLogs,
        List<WaterLogExport> waterLogs,
        List<WeightLogExport> weightLogs,
        List<TargetHistoryExport> targetHistory,
        List<FoodItemResponse> customFoods,
        List<RecipeExport> recipes
) {
    public record UserExport(UUID id, String fullName, String email, LocalDateTime createdAt) {}

    public record FoodLogExport(
            Long id,
            LocalDate date,
            String mealType,
            boolean isQuickAdd,
            String foodName,
            BigDecimal quantity,
            BigDecimal caloriesKcal,
            BigDecimal proteinG,
            BigDecimal carbsG,
            BigDecimal fatG,
            BigDecimal fiberG,
            LocalDateTime createdAt
    ) {}

    public record WaterLogExport(Long id, LocalDate date, Integer amountMl, LocalDateTime createdAt) {}

    public record WeightLogExport(Long id, LocalDate date, BigDecimal weightKg, String note, LocalDateTime updatedAt) {}

    public record TargetHistoryExport(
            LocalDate effectiveDate,
            BigDecimal caloriesKcal,
            BigDecimal proteinGrams,
            BigDecimal carbsGrams,
            BigDecimal fatGrams,
            BigDecimal fiberGrams,
            BigDecimal waterMl
    ) {}

    public record RecipeExport(
            UUID id,
            String name,
            String mealType,
            Integer servings,
            Integer prepTimeMinutes,
            Integer cookTimeMinutes,
            String difficulty,
            List<String> dietaryTags
    ) {}
}
