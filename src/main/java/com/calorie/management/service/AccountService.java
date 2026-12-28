package com.calorie.management.service;

import com.calorie.management.auth.refresh.RefreshTokenRepository;
import com.calorie.management.dto.AccountExportResponse;
import com.calorie.management.dto.AccountExportResponse.*;
import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.dto.UserProfileResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.Recipe;
import com.calorie.management.entity.User;
import com.calorie.management.entity.UserProfile;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final DailyFoodLogRepository foodLogRepository;
    private final DailyWaterLogRepository waterLogRepository;
    private final UserWeightLogRepository weightLogRepository;
    private final UserTargetHistoryRepository targetHistoryRepository;
    private final FoodItemRepository foodItemRepository;
    private final RecipeRepository recipeRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Transactional(readOnly = true)
    public AccountExportResponse exportData(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        UserProfile profile = userProfileRepository.findByUserId(userId).orElse(null);
        UserExport userExport = new UserExport(
                user.getId(),
                profile != null ? profile.getFullName() : null,
                user.getEmail(),
                user.getCreatedAt()
        );

        UserProfileResponse profileExport = profile == null ? null : new UserProfileResponse(
                userId,
                profile.getFullName(),
                profile.getAge(),
                profile.getGender(),
                profile.getHeightCm(),
                profile.getWeightKg(),
                profile.getActivityLevel(),
                profile.getGoalType(),
                profile.getTargetWeightKg(),
                profile.getWeeklyPaceKg()
        );

        List<FoodLogExport> foodLogs = foodLogRepository.findAllByUserIdWithNames(userId).stream()
                .map(this::toFoodLogExport)
                .toList();

        List<WaterLogExport> waterLogs = waterLogRepository.findByUserIdOrderByDateAscIdAsc(userId).stream()
                .map(w -> new WaterLogExport(w.getId(), w.getDate(), w.getAmountMl(), w.getCreatedAt()))
                .toList();

        List<WeightLogExport> weightLogs = weightLogRepository.findByUserIdOrderByDateAsc(userId).stream()
                .map(w -> new WeightLogExport(w.getId(), w.getDate(), w.getWeightKg(), w.getNote(), w.getUpdatedAt()))
                .toList();

        List<TargetHistoryExport> targetHistory = targetHistoryRepository.findByUserIdOrderByEffectiveDateAsc(userId).stream()
                .map(t -> new TargetHistoryExport(
                        t.getEffectiveDate(),
                        t.getTargetCalories(),
                        t.getTargetProteinGrams(),
                        t.getTargetCarbsGrams(),
                        t.getTargetFatGrams(),
                        t.getTargetFiberGrams(),
                        t.getTargetWaterMl()
                ))
                .toList();

        List<FoodItemResponse> customFoods = foodItemRepository
                .findCustomByUserWithNutrition(userId, PageRequest.of(0, 500)).stream()
                .map(FoodItemService::toResponse)
                .toList();

        List<RecipeExport> recipes = recipeRepository.findActiveByUserWithNutrition(userId).stream()
                .map(this::toRecipeExport)
                .toList();

        return new AccountExportResponse(
                LocalDateTime.now(),
                userExport,
                profileExport,
                foodLogs,
                waterLogs,
                weightLogs,
                targetHistory,
                customFoods,
                recipes
        );
    }

    @Transactional
    public void deleteAccount(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        refreshTokenRepository.deleteByUserId(userId);
        userRepository.delete(user);
    }

    private FoodLogExport toFoodLogExport(DailyFoodLog l) {
        String name = Boolean.TRUE.equals(l.getIsQuickAdd()) && l.getCustomName() != null
                ? l.getCustomName()
                : l.getFoodItem() != null
                        ? l.getFoodItem().getName()
                        : l.getRecipe() != null
                                ? l.getRecipe().getName()
                                : "Deleted item";
        return new FoodLogExport(
                l.getId(),
                l.getDate(),
                l.getMealType() != null ? l.getMealType().name() : null,
                Boolean.TRUE.equals(l.getIsQuickAdd()),
                name,
                l.getQuantity(),
                l.getCalories(),
                l.getProteinG(),
                l.getCarbsG(),
                l.getFatG(),
                l.getFiberG(),
                l.getCreatedAt()
        );
    }

    private RecipeExport toRecipeExport(Recipe r) {
        List<String> tags = r.getDietaryTags() == null || r.getDietaryTags().isBlank()
                ? List.of()
                : Arrays.stream(r.getDietaryTags().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();
        return new RecipeExport(
                r.getId(),
                r.getName(),
                r.getMealType() != null ? r.getMealType().name() : null,
                r.getServings(),
                r.getPrepTimeMinutes(),
                r.getCookTimeMinutes(),
                r.getDifficulty(),
                tags
        );
    }
}
