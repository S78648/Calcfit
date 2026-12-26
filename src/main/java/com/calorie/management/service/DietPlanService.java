package com.calorie.management.service;

import com.calorie.management.dto.DietPlanResponse;
import com.calorie.management.dto.DietPlanResponse.DietPlanMealResponse;
import com.calorie.management.dto.MealSwapOptionResponse;
import com.calorie.management.dto.SwapDietPlanMealRequest;
import com.calorie.management.dto.UserTargetResponse;
import com.calorie.management.entity.DietPlan;
import com.calorie.management.entity.DietPlanMeal;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.User;
import com.calorie.management.enums.CreatedByEnum;
import com.calorie.management.enums.MealTypeEnum;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DietPlanMealRepository;
import com.calorie.management.repository.DietPlanRepository;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DietPlanService {

    private static final BigDecimal DEFAULT_TARGET_KCAL = new BigDecimal("2000.00");
    private static final BigDecimal MIN_FOOD_KCAL = new BigDecimal("30.00");
    private static final BigDecimal QUARTER = new BigDecimal("0.25");
    private static final BigDecimal MIN_PORTION = new BigDecimal("0.50");
    private static final BigDecimal MAX_PORTION = new BigDecimal("5.00");

    private static final List<MealTypeEnum> ORDERED_MEALS = List.of(
            MealTypeEnum.BREAKFAST,
            MealTypeEnum.LUNCH,
            MealTypeEnum.DINNER,
            MealTypeEnum.SNACK
    );

    private static final Map<MealTypeEnum, BigDecimal> MEAL_SHARES = Map.of(
            MealTypeEnum.BREAKFAST, new BigDecimal("0.25"),
            MealTypeEnum.LUNCH, new BigDecimal("0.35"),
            MealTypeEnum.DINNER, new BigDecimal("0.28"),
            MealTypeEnum.SNACK, new BigDecimal("0.12")
    );

    // Friendly Indian meal keyword affinity so generated plans feel realistic.
    private static final Map<MealTypeEnum, Set<String>> MEAL_KEYWORDS = Map.of(
            MealTypeEnum.BREAKFAST, Set.of("oatmeal", "poha", "idli", "cheela", "egg", "banana"),
            MealTypeEnum.LUNCH, Set.of("dal", "rice", "roti", "paneer", "chicken", "khichdi"),
            MealTypeEnum.DINNER, Set.of("khichdi", "paneer", "dal", "roti", "chicken", "curd"),
            MealTypeEnum.SNACK, Set.of("almond", "yogurt", "curd", "chaas", "banana", "egg")
    );

    private final DietPlanRepository dietPlanRepository;
    private final DietPlanMealRepository dietPlanMealRepository;
    private final FoodItemRepository foodItemRepository;
    private final UserRepository userRepository;
    private final TargetHistoryService targetHistoryService;

    @Transactional
    public DietPlanResponse getOrGenerate(UUID userId, LocalDate date) {
        return dietPlanRepository.findByUserIdAndDate(userId, date)
                .map(this::toResponse)
                .orElseGet(() -> generatePlan(userId, date, 0));
    }

    @Transactional
    public DietPlanResponse regenerate(UUID userId, LocalDate date) {
        dietPlanRepository.findByUserIdAndDate(userId, date).ifPresent(existing -> {
            List<DietPlanMeal> oldMeals = dietPlanMealRepository.findByDietPlanIdWithFood(existing.getId());
            dietPlanMealRepository.deleteAll(oldMeals);
            dietPlanRepository.delete(existing);
            dietPlanRepository.flush();
        });
        int salt = (int) (System.nanoTime() & 0x7FFFFFFF);
        return generatePlan(userId, date, salt);
    }

    @Transactional(readOnly = true)
    public List<MealSwapOptionResponse> getSwaps(UUID userId, UUID mealId) {
        DietPlanMeal currentMeal = dietPlanMealRepository.findByIdAndUserIdWithFood(mealId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Diet plan meal not found"));

        BigDecimal targetKcal = currentMeal.getFoodItem() != null
                ? currentMeal.getFoodItem().getNutritionProfile().getMacros().getCaloriesKcal()
                        .multiply(currentMeal.getSuggestedQuantity())
                : resolveTargetKcal(userId, currentMeal.getDietPlan().getDate())
                        .multiply(MEAL_SHARES.getOrDefault(currentMeal.getMealType(), QUARTER));

        BigDecimal currentProtein = currentMeal.getFoodItem() != null
                ? currentMeal.getFoodItem().getNutritionProfile().getMacros().getProteinG()
                        .multiply(currentMeal.getSuggestedQuantity())
                : BigDecimal.ZERO;

        UUID currentFoodId = currentMeal.getFoodItem() != null ? currentMeal.getFoodItem().getId() : null;
        List<FoodItem> pool = loadEligibleFoods();

        return pool.stream()
                .filter(f -> !f.getId().equals(currentFoodId))
                .map(f -> buildSwapOption(f, targetKcal, currentProtein))
                .sorted(Comparator.comparing(opt -> opt.score()))
                .limit(4)
                .map(ScoredSwap::response)
                .toList();
    }

    @Transactional
    public DietPlanResponse swapMeal(UUID userId, UUID mealId, SwapDietPlanMealRequest request) {
        DietPlanMeal meal = dietPlanMealRepository.findByIdAndUserIdWithFood(mealId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Diet plan meal not found"));

        FoodItem replacement = foodItemRepository.findActiveByIdWithNutrition(request.foodItemId())
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));

        BigDecimal newQty;
        if (request.suggestedQuantity() != null) {
            newQty = scale(request.suggestedQuantity());
        } else {
            BigDecimal slotTarget = meal.getFoodItem() != null
                    ? meal.getFoodItem().getNutritionProfile().getMacros().getCaloriesKcal()
                            .multiply(meal.getSuggestedQuantity())
                    : resolveTargetKcal(userId, meal.getDietPlan().getDate())
                            .multiply(MEAL_SHARES.getOrDefault(meal.getMealType(), QUARTER));
            newQty = computePortion(replacement.getNutritionProfile().getMacros().getCaloriesKcal(), slotTarget);
        }

        meal.setFoodItem(replacement);
        meal.setRecipe(null);
        meal.setSuggestedQuantity(newQty);
        dietPlanMealRepository.save(meal);

        DietPlan plan = meal.getDietPlan();
        plan.setCreatedBy(CreatedByEnum.USER);
        dietPlanRepository.save(plan);

        return toResponse(plan);
    }

    private DietPlanResponse generatePlan(UUID userId, LocalDate date, int salt) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<FoodItem> pool = loadEligibleFoods();
        if (pool.isEmpty()) {
            throw new InvalidRequestException("No active foods available to generate a diet plan");
        }

        BigDecimal dailyTarget = resolveTargetKcal(userId, date);
        DietPlan plan = dietPlanRepository.save(DietPlan.builder()
                .user(user)
                .date(date)
                .calorieTarget(scale(dailyTarget))
                .createdBy(CreatedByEnum.SYSTEM)
                .build());

        List<DietPlanMeal> meals = new ArrayList<>();
        List<UUID> usedIds = new ArrayList<>();

        for (MealTypeEnum mealType : ORDERED_MEALS) {
            BigDecimal slotTarget = dailyTarget.multiply(MEAL_SHARES.get(mealType));
            FoodItem picked = pickFood(pool, mealType, userId, date, salt, usedIds);
            usedIds.add(picked.getId());

            BigDecimal qty = computePortion(picked.getNutritionProfile().getMacros().getCaloriesKcal(), slotTarget);
            meals.add(DietPlanMeal.builder()
                    .dietPlan(plan)
                    .mealType(mealType)
                    .foodItem(picked)
                    .suggestedQuantity(qty)
                    .build());
        }

        dietPlanMealRepository.saveAll(meals);
        return toResponse(plan);
    }

    private List<FoodItem> loadEligibleFoods() {
        return foodItemRepository.findActiveWithNutrition(PageRequest.of(0, 50)).stream()
                .filter(f -> f.getNutritionProfile().getMacros().getCaloriesKcal().compareTo(MIN_FOOD_KCAL) >= 0)
                .toList();
    }

    private FoodItem pickFood(
            List<FoodItem> pool,
            MealTypeEnum mealType,
            UUID userId,
            LocalDate date,
            int salt,
            List<UUID> usedIds
    ) {
        Set<String> keywords = MEAL_KEYWORDS.getOrDefault(mealType, Set.of());
        List<FoodItem> matched = pool.stream()
                .filter(f -> !usedIds.contains(f.getId()))
                .filter(f -> {
                    String lower = f.getName().toLowerCase();
                    return keywords.stream().anyMatch(lower::contains);
                })
                .toList();

        List<FoodItem> candidates = !matched.isEmpty()
                ? matched
                : pool.stream().filter(f -> !usedIds.contains(f.getId())).toList();

        if (candidates.isEmpty()) candidates = pool;

        int hash = Math.abs(Objects.hash(userId, date, mealType, salt));
        return candidates.get(hash % candidates.size());
    }

    private BigDecimal resolveTargetKcal(UUID userId, LocalDate date) {
        UserTargetResponse target = targetHistoryService.resolveForDate(userId, date);
        if (target == null || target.caloriesKcal() == null || target.caloriesKcal().compareTo(BigDecimal.ZERO) <= 0) {
            return DEFAULT_TARGET_KCAL;
        }
        return target.caloriesKcal();
    }

    /** Rounds portion to nearest 0.25 serving, clamped between 0.50 and 5.00. */
    static BigDecimal computePortion(BigDecimal kcalPerServing, BigDecimal targetMealKcal) {
        if (kcalPerServing == null || kcalPerServing.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal raw = targetMealKcal.divide(kcalPerServing, 4, RoundingMode.HALF_UP);
        BigDecimal quarters = raw.divide(QUARTER, 0, RoundingMode.HALF_UP);
        BigDecimal rounded = quarters.multiply(QUARTER).setScale(2, RoundingMode.HALF_UP);
        if (rounded.compareTo(MIN_PORTION) < 0) return MIN_PORTION;
        if (rounded.compareTo(MAX_PORTION) > 0) return MAX_PORTION;
        return rounded;
    }

    private record ScoredSwap(MealSwapOptionResponse response, BigDecimal score) {}

    private ScoredSwap buildSwapOption(FoodItem food, BigDecimal targetKcal, BigDecimal currentProtein) {
        NutritionProfile np = food.getNutritionProfile();
        NutritionMacros m = np.getMacros();
        BigDecimal qty = computePortion(m.getCaloriesKcal(), targetKcal);

        BigDecimal kcal = multiply(m.getCaloriesKcal(), qty);
        BigDecimal protein = multiply(m.getProteinG(), qty);
        BigDecimal carbs = multiply(m.getCarbsG(), qty);
        BigDecimal fat = multiply(m.getFatG(), qty);
        BigDecimal fiber = multiply(m.getFiberG(), qty);
        BigDecimal kcalDiff = scale(kcal.subtract(targetKcal));

        // Weighted distance: prioritize calorie closeness + similar protein content.
        BigDecimal score = kcalDiff.abs().add(protein.subtract(currentProtein).abs().multiply(BigDecimal.valueOf(4)));

        return new ScoredSwap(
                new MealSwapOptionResponse(
                        food.getId(), food.getName(), qty,
                        np.getReferenceQuantity(), np.getReferenceUnit(),
                        kcal, kcalDiff, protein, carbs, fat, fiber
                ),
                score
        );
    }

    private DietPlanResponse toResponse(DietPlan plan) {
        List<DietPlanMeal> rows = dietPlanMealRepository.findByDietPlanIdWithFood(plan.getId());
        rows.sort(Comparator.comparingInt(m -> ORDERED_MEALS.indexOf(m.getMealType())));

        BigDecimal plannedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<DietPlanMealResponse> mealResponses = new ArrayList<>();

        for (DietPlanMeal row : rows) {
            FoodItem food = row.getFoodItem();
            if (food == null) continue;
            NutritionProfile np = food.getNutritionProfile();
            NutritionMacros m = np.getMacros();
            BigDecimal qty = scale(row.getSuggestedQuantity());
            BigDecimal kcal = multiply(m.getCaloriesKcal(), qty);
            plannedTotal = plannedTotal.add(kcal);

            mealResponses.add(new DietPlanMealResponse(
                    row.getId(),
                    row.getMealType(),
                    food.getId(),
                    food.getName(),
                    qty,
                    np.getReferenceQuantity(),
                    np.getReferenceUnit(),
                    kcal,
                    multiply(m.getProteinG(), qty),
                    multiply(m.getCarbsG(), qty),
                    multiply(m.getFatG(), qty),
                    multiply(m.getFiberG(), qty)
            ));
        }

        return new DietPlanResponse(
                plan.getId(),
                plan.getDate(),
                scale(plan.getCalorieTarget()),
                scale(plannedTotal),
                plan.getCreatedBy(),
                mealResponses
        );
    }

    private static BigDecimal multiply(BigDecimal a, BigDecimal b) {
        return a.multiply(b).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal scale(BigDecimal v) {
        return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
    }
}
