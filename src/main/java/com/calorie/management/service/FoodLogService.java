package com.calorie.management.service;

import com.calorie.management.dto.CreateFoodLogRequest;
import com.calorie.management.dto.DailyFoodLogListResponse;
import com.calorie.management.dto.DailyFoodLogListResponse.MacroTotals;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.User;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FoodLogService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final DailyFoodLogRepository dailyFoodLogRepository;
    private final FoodItemRepository foodItemRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public DailyFoodLogListResponse getByDate(UUID userId, LocalDate date) {
        List<DailyFoodLog> logs = dailyFoodLogRepository.findByUserIdAndDateWithDetails(userId, date);
        List<FoodLogResponse> entries = logs.stream()
                .map(this::toResponse)
                .toList();

        BigDecimal calories = ZERO;
        BigDecimal protein = ZERO;
        BigDecimal carbs = ZERO;
        BigDecimal fat = ZERO;
        BigDecimal fiber = ZERO;

        for (DailyFoodLog log : logs) {
            calories = calories.add(log.getCalories());
            protein = protein.add(log.getProteinG());
            carbs = carbs.add(log.getCarbsG());
            fat = fat.add(log.getFatG());
            fiber = fiber.add(log.getFiberG());
        }

        MacroTotals totals = new MacroTotals(
                scale(calories),
                scale(protein),
                scale(carbs),
                scale(fat),
                scale(fiber)
        );
        return new DailyFoodLogListResponse(date, totals, entries);
    }

    @Transactional
    public FoodLogResponse create(UUID userId, CreateFoodLogRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        FoodItem food = foodItemRepository.findActiveByIdWithNutrition(request.foodItemId())
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));

        NutritionProfile profile = food.getNutritionProfile();
        NutritionMacros macros = profile.getMacros();
        BigDecimal qty = scale(request.quantity());

        BigDecimal calories = multiply(macros.getCaloriesKcal(), qty);
        BigDecimal protein = multiply(macros.getProteinG(), qty);
        BigDecimal carbs = multiply(macros.getCarbsG(), qty);
        BigDecimal fat = multiply(macros.getFatG(), qty);
        BigDecimal fiber = multiply(macros.getFiberG(), qty);

        String snapshot = buildSnapshot(food, profile, qty, calories, protein, carbs, fat, fiber);

        DailyFoodLog log = DailyFoodLog.builder()
                .user(user)
                .date(request.date())
                .mealType(request.mealType())
                .foodItem(food)
                .nutritionProfile(profile)
                .quantity(qty)
                .calories(calories)
                .proteinG(protein)
                .carbsG(carbs)
                .fatG(fat)
                .fiberG(fiber)
                .nutritionSnapshot(snapshot)
                .build();

        DailyFoodLog saved = dailyFoodLogRepository.save(log);
        return toResponse(saved);
    }

    @Transactional
    public void delete(UUID userId, Long logId) {
        // Ownership check: never leak whether another user's log ID exists.
        DailyFoodLog log = dailyFoodLogRepository.findByIdAndUserId(logId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Food log entry not found"));
        dailyFoodLogRepository.delete(log);
    }

    private String buildSnapshot(
            FoodItem food,
            NutritionProfile profile,
            BigDecimal qty,
            BigDecimal calories,
            BigDecimal protein,
            BigDecimal carbs,
            BigDecimal fat,
            BigDecimal fiber
    ) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("foodName", food.getName());
        snapshot.put("servingSize", food.getServingSize());
        snapshot.put("referenceQuantity", profile.getReferenceQuantity());
        snapshot.put("referenceUnit", profile.getReferenceUnit());
        snapshot.put("quantity", qty);
        snapshot.put("caloriesKcal", calories);
        snapshot.put("proteinG", protein);
        snapshot.put("carbsG", carbs);
        snapshot.put("fatG", fat);
        snapshot.put("fiberG", fiber);
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize nutrition snapshot", e);
        }
    }

    private FoodLogResponse toResponse(DailyFoodLog log) {
        NutritionProfile profile = log.getNutritionProfile();
        FoodItem food = log.getFoodItem();
        return new FoodLogResponse(
                log.getId(),
                log.getDate(),
                log.getMealType(),
                food != null ? food.getId() : null,
                resolveFoodName(log),
                scale(log.getQuantity()),
                profile.getReferenceQuantity(),
                profile.getReferenceUnit(),
                scale(log.getCalories()),
                scale(log.getProteinG()),
                scale(log.getCarbsG()),
                scale(log.getFatG()),
                scale(log.getFiberG()),
                log.getCreatedAt()
        );
    }

    private String resolveFoodName(DailyFoodLog log) {
        if (log.getFoodItem() != null) {
            return log.getFoodItem().getName();
        }
        try {
            Object name = objectMapper.readTree(log.getNutritionSnapshot()).path("foodName").asText("");
            if (!name.toString().isBlank()) {
                return name.toString();
            }
        } catch (JsonProcessingException ignored) {
            // Fall back below if legacy snapshot JSON lacks foodName.
        }
        return "Deleted food item";
    }

    private static BigDecimal multiply(BigDecimal perServing, BigDecimal qty) {
        return perServing.multiply(qty).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
