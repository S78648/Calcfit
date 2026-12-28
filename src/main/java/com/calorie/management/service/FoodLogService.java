package com.calorie.management.service;

import com.calorie.management.dto.CopyFoodLogsRequest;
import com.calorie.management.dto.CopyFoodLogsResponse;
import com.calorie.management.dto.CreateFoodLogRequest;
import com.calorie.management.dto.DailyFoodLogListResponse;
import com.calorie.management.dto.DailyFoodLogListResponse.MacroTotals;
import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.dto.QuickAddFoodLogRequest;
import com.calorie.management.dto.UpdateFoodLogRequest;
import com.calorie.management.dto.UserTargetResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.User;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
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
    private static final BigDecimal ONE = BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
    public static final int DEFAULT_RECENT_LIMIT = 8;
    public static final int MAX_RECENT_LIMIT = 20;

    private final DailyFoodLogRepository dailyFoodLogRepository;
    private final FoodItemRepository foodItemRepository;
    private final UserRepository userRepository;
    private final TargetHistoryService targetHistoryService;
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
        UserTargetResponse dailyTarget = targetHistoryService.resolveForDate(userId, date);
        return new DailyFoodLogListResponse(date, totals, dailyTarget, entries);
    }

    @Transactional(readOnly = true)
    public List<FoodItemResponse> getRecentFoods(UUID userId, Integer limit) {
        int resolved = limit == null ? DEFAULT_RECENT_LIMIT : limit;
        if (resolved < 1 || resolved > MAX_RECENT_LIMIT) {
            throw new InvalidRequestException("limit: must be between 1 and " + MAX_RECENT_LIMIT);
        }

        // Over-fetch recent log rows so deduplication still yields up to `resolved` distinct foods.
        List<DailyFoodLog> recentLogs = dailyFoodLogRepository.findRecentCatalogLogsByUser(
                userId, PageRequest.of(0, Math.min(resolved * 5, 100))
        );

        Map<UUID, FoodItemResponse> unique = new LinkedHashMap<>();
        for (DailyFoodLog log : recentLogs) {
            FoodItem food = log.getFoodItem();
            if (food != null && !unique.containsKey(food.getId())) {
                unique.put(food.getId(), FoodItemService.toResponse(food));
                if (unique.size() >= resolved) break;
            }
        }
        return List.copyOf(unique.values());
    }

    @Transactional
    public FoodLogResponse create(UUID userId, CreateFoodLogRequest request) {
        rejectFarFutureDate(request.date());

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        FoodItem food = foodItemRepository.findVisibleByIdWithNutrition(request.foodItemId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));

        NutritionProfile profile = food.getNutritionProfile();
        NutritionMacros macros = profile.getMacros();
        BigDecimal qty = scale(request.quantity());

        BigDecimal calories = multiply(macros.getCaloriesKcal(), qty);
        BigDecimal protein = multiply(macros.getProteinG(), qty);
        BigDecimal carbs = multiply(macros.getCarbsG(), qty);
        BigDecimal fat = multiply(macros.getFatG(), qty);
        BigDecimal fiber = multiply(macros.getFiberG(), qty);

        String snapshot = buildSnapshot(
                food.getName(), food.getServingSize(), profile.getReferenceQuantity(), profile.getReferenceUnit(),
                qty, calories, protein, carbs, fat, fiber
        );

        DailyFoodLog log = DailyFoodLog.builder()
                .user(user)
                .date(request.date())
                .mealType(request.mealType())
                .isQuickAdd(false)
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

        return toResponse(dailyFoodLogRepository.save(log));
    }

    @Transactional
    public FoodLogResponse quickAdd(UUID userId, QuickAddFoodLogRequest request) {
        rejectFarFutureDate(request.date());

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String cleanName = request.name().trim();
        BigDecimal calories = scale(request.caloriesKcal());
        BigDecimal protein = scale(request.proteinG() != null ? request.proteinG() : ZERO);
        BigDecimal carbs = scale(request.carbsG() != null ? request.carbsG() : ZERO);
        BigDecimal fat = scale(request.fatG() != null ? request.fatG() : ZERO);
        BigDecimal fiber = scale(request.fiberG() != null ? request.fiberG() : ZERO);

        String snapshot = buildSnapshot(
                cleanName, null, null, "serving",
                ONE, calories, protein, carbs, fat, fiber
        );

        DailyFoodLog log = DailyFoodLog.builder()
                .user(user)
                .date(request.date())
                .mealType(request.mealType())
                .isQuickAdd(true)
                .customName(cleanName)
                .quantity(ONE)
                .calories(calories)
                .proteinG(protein)
                .carbsG(carbs)
                .fatG(fat)
                .fiberG(fiber)
                .nutritionSnapshot(snapshot)
                .build();

        return toResponse(dailyFoodLogRepository.save(log));
    }

    @Transactional
    public FoodLogResponse update(UUID userId, Long logId, UpdateFoodLogRequest request) {
        DailyFoodLog log = dailyFoodLogRepository.findByIdAndUserIdWithDetails(logId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Food log entry not found"));

        BigDecimal newQty = scale(request.quantity());
        BigDecimal oldQty = log.getQuantity();

        BigDecimal calories;
        BigDecimal protein;
        BigDecimal carbs;
        BigDecimal fat;
        BigDecimal fiber;

        if (Boolean.TRUE.equals(log.getIsQuickAdd()) || log.getNutritionProfile() == null) {
            // Rescale proportionally from the existing snapshot.
            calories = rescale(log.getCalories(), oldQty, newQty);
            protein = rescale(log.getProteinG(), oldQty, newQty);
            carbs = rescale(log.getCarbsG(), oldQty, newQty);
            fat = rescale(log.getFatG(), oldQty, newQty);
            fiber = rescale(log.getFiberG(), oldQty, newQty);
        } else {
            NutritionMacros macros = log.getNutritionProfile().getMacros();
            calories = multiply(macros.getCaloriesKcal(), newQty);
            protein = multiply(macros.getProteinG(), newQty);
            carbs = multiply(macros.getCarbsG(), newQty);
            fat = multiply(macros.getFatG(), newQty);
            fiber = multiply(macros.getFiberG(), newQty);
        }

        NutritionProfile profile = log.getNutritionProfile();
        FoodItem food = log.getFoodItem();
        String foodName = resolveFoodName(log);

        log.setMealType(request.mealType());
        log.setQuantity(newQty);
        log.setCalories(calories);
        log.setProteinG(protein);
        log.setCarbsG(carbs);
        log.setFatG(fat);
        log.setFiberG(fiber);
        log.setNutritionSnapshot(buildSnapshot(
                foodName,
                food != null ? food.getServingSize() : null,
                profile != null ? profile.getReferenceQuantity() : null,
                profile != null ? profile.getReferenceUnit() : "serving",
                newQty, calories, protein, carbs, fat, fiber
        ));

        return toResponse(dailyFoodLogRepository.save(log));
    }

    @Transactional
    public CopyFoodLogsResponse copy(UUID userId, CopyFoodLogsRequest request) {
        rejectFarFutureDate(request.targetDate());
        if (request.sourceDate().equals(request.targetDate())) {
            throw new InvalidRequestException("targetDate: cannot copy meals onto the same date");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<DailyFoodLog> sourceLogs = dailyFoodLogRepository
                .findByUserIdAndDateWithDetails(userId, request.sourceDate())
                .stream()
                .filter(log -> request.mealType() == null || log.getMealType() == request.mealType())
                .toList();

        int copiedCount = 0;
        for (DailyFoodLog src : sourceLogs) {
            FoodItem activeFood = src.getFoodItem() != null && src.getFoodItem().getDeletedAt() == null
                    ? src.getFoodItem()
                    : null;
            boolean treatAsQuickAdd = Boolean.TRUE.equals(src.getIsQuickAdd())
                    || (activeFood == null && src.getRecipe() == null);

            String foodName = resolveFoodName(src);
            NutritionProfile profile = activeFood != null ? src.getNutritionProfile() : null;

            DailyFoodLog copy = DailyFoodLog.builder()
                    .user(user)
                    .date(request.targetDate())
                    .mealType(src.getMealType())
                    .isQuickAdd(treatAsQuickAdd)
                    .customName(treatAsQuickAdd ? foodName : null)
                    .foodItem(activeFood)
                    .recipe(src.getRecipe())
                    .nutritionProfile(profile)
                    .quantity(scale(src.getQuantity()))
                    .calories(scale(src.getCalories()))
                    .proteinG(scale(src.getProteinG()))
                    .carbsG(scale(src.getCarbsG()))
                    .fatG(scale(src.getFatG()))
                    .fiberG(scale(src.getFiberG()))
                    .nutritionSnapshot(src.getNutritionSnapshot())
                    .build();

            dailyFoodLogRepository.save(copy);
            copiedCount++;
        }

        DailyFoodLogListResponse targetDay = getByDate(userId, request.targetDate());
        return new CopyFoodLogsResponse(copiedCount, targetDay);
    }

    @Transactional
    public void delete(UUID userId, Long logId) {
        // Ownership check: never leak whether another user's log ID exists.
        DailyFoodLog log = dailyFoodLogRepository.findByIdAndUserId(logId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Food log entry not found"));
        dailyFoodLogRepository.delete(log);
    }

    /** Allow +1 day buffer so UTC servers never reject "today" for users east of UTC (e.g. IST). */
    static void rejectFarFutureDate(LocalDate date) {
        if (date.isAfter(LocalDate.now().plusDays(1))) {
            throw new InvalidRequestException("date: cannot log intake for a future date");
        }
    }

    private String buildSnapshot(
            String foodName,
            BigDecimal servingSize,
            BigDecimal referenceQuantity,
            String referenceUnit,
            BigDecimal qty,
            BigDecimal calories,
            BigDecimal protein,
            BigDecimal carbs,
            BigDecimal fat,
            BigDecimal fiber
    ) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("foodName", foodName);
        snapshot.put("servingSize", servingSize);
        snapshot.put("referenceQuantity", referenceQuantity);
        snapshot.put("referenceUnit", referenceUnit);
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
        boolean quick = Boolean.TRUE.equals(log.getIsQuickAdd());
        return new FoodLogResponse(
                log.getId(),
                log.getDate(),
                log.getMealType(),
                quick,
                food != null ? food.getId() : null,
                resolveFoodName(log),
                scale(log.getQuantity()),
                profile != null ? profile.getReferenceQuantity() : null,
                profile != null ? profile.getReferenceUnit() : "serving",
                scale(log.getCalories()),
                scale(log.getProteinG()),
                scale(log.getCarbsG()),
                scale(log.getFatG()),
                scale(log.getFiberG()),
                log.getCreatedAt()
        );
    }

    private String resolveFoodName(DailyFoodLog log) {
        if (Boolean.TRUE.equals(log.getIsQuickAdd()) && log.getCustomName() != null && !log.getCustomName().isBlank()) {
            return log.getCustomName();
        }
        if (log.getFoodItem() != null) {
            return log.getFoodItem().getName();
        }
        if (log.getRecipe() != null) {
            return log.getRecipe().getName();
        }
        try {
            String name = objectMapper.readTree(log.getNutritionSnapshot()).path("foodName").asText("");
            if (!name.isBlank()) return name;
        } catch (JsonProcessingException ignored) {
            // Fall back below if legacy snapshot JSON lacks foodName.
        }
        return "Deleted food item";
    }

    private static BigDecimal multiply(BigDecimal perServing, BigDecimal qty) {
        return perServing.multiply(qty).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal rescale(BigDecimal currentTotal, BigDecimal oldQty, BigDecimal newQty) {
        if (oldQty == null || oldQty.compareTo(BigDecimal.ZERO) <= 0) {
            return scale(currentTotal);
        }
        return currentTotal
                .multiply(newQty)
                .divide(oldQty, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
