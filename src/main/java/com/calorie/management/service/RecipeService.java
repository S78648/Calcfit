package com.calorie.management.service;

import com.calorie.management.dto.CreateRecipeRequest;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.dto.LogRecipeRequest;
import com.calorie.management.dto.RecipeResponse;
import com.calorie.management.dto.RecipeResponse.MacroPerServing;
import com.calorie.management.dto.RecipeResponse.RecipeIngredientResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.Recipe;
import com.calorie.management.entity.RecipeFoodItem;
import com.calorie.management.entity.RecipeStep;
import com.calorie.management.entity.User;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.NutritionProfileRepository;
import com.calorie.management.repository.RecipeFoodItemRepository;
import com.calorie.management.repository.RecipeRepository;
import com.calorie.management.repository.RecipeStepRepository;
import com.calorie.management.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RecipeService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final RecipeRepository recipeRepository;
    private final RecipeFoodItemRepository recipeFoodItemRepository;
    private final RecipeStepRepository recipeStepRepository;
    private final FoodItemRepository foodItemRepository;
    private final NutritionProfileRepository nutritionProfileRepository;
    private final DailyFoodLogRepository dailyFoodLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<RecipeResponse> list(UUID userId) {
        return recipeRepository.findActiveByUserWithNutrition(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RecipeResponse getById(UUID userId, UUID recipeId) {
        Recipe recipe = recipeRepository.findActiveByIdAndUserWithNutrition(recipeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found"));
        return toResponse(recipe);
    }

    @Transactional
    public RecipeResponse create(UUID userId, CreateRecipeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        BigDecimal totalKcal = ZERO;
        BigDecimal totalP = ZERO;
        BigDecimal totalC = ZERO;
        BigDecimal totalF = ZERO;
        BigDecimal totalFib = ZERO;

        List<FoodItem> resolvedFoods = new ArrayList<>();
        List<BigDecimal> resolvedServings = new ArrayList<>();

        for (CreateRecipeRequest.IngredientInput ing : request.ingredients()) {
            FoodItem food = foodItemRepository.findVisibleByIdWithNutrition(ing.foodItemId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Food item not found: " + ing.foodItemId()));
            BigDecimal qty = scale(ing.servings());
            NutritionMacros m = food.getNutritionProfile().getMacros();

            totalKcal = totalKcal.add(m.getCaloriesKcal().multiply(qty));
            totalP = totalP.add(m.getProteinG().multiply(qty));
            totalC = totalC.add(m.getCarbsG().multiply(qty));
            totalF = totalF.add(m.getFatG().multiply(qty));
            totalFib = totalFib.add(m.getFiberG().multiply(qty));

            resolvedFoods.add(food);
            resolvedServings.add(qty);
        }

        BigDecimal servingsDiv = BigDecimal.valueOf(request.servings());
        NutritionProfile profile = NutritionProfile.builder()
                .referenceQuantity(BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP))
                .referenceUnit("serving")
                .build();
        NutritionMacros perServingMacros = NutritionMacros.builder()
                .nutritionProfile(profile)
                .caloriesKcal(divide(totalKcal, servingsDiv))
                .proteinG(divide(totalP, servingsDiv))
                .carbsG(divide(totalC, servingsDiv))
                .fatG(divide(totalF, servingsDiv))
                .fiberG(divide(totalFib, servingsDiv))
                .build();
        profile.setMacros(perServingMacros);
        NutritionProfile savedProfile = nutritionProfileRepository.save(profile);

        String tagsCsv = request.dietaryTags() == null || request.dietaryTags().isEmpty()
                ? null
                : String.join(",", request.dietaryTags().stream()
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .distinct()
                        .toList());

        Recipe recipe = Recipe.builder()
                .user(user)
                .name(request.name().trim())
                .mealType(request.mealType())
                .prepTimeMinutes(request.prepTimeMinutes() != null ? request.prepTimeMinutes() : 0)
                .cookTimeMinutes(request.cookTimeMinutes() != null ? request.cookTimeMinutes() : 0)
                .servings(request.servings())
                .difficulty(request.difficulty() != null ? request.difficulty() : "MEDIUM")
                .dietaryTags(tagsCsv)
                .nutritionProfile(savedProfile)
                .build();
        Recipe savedRecipe = recipeRepository.save(recipe);

        List<RecipeFoodItem> itemsToSave = new ArrayList<>();
        for (int i = 0; i < resolvedFoods.size(); i++) {
            itemsToSave.add(RecipeFoodItem.builder()
                    .recipe(savedRecipe)
                    .foodItem(resolvedFoods.get(i))
                    .servings(resolvedServings.get(i))
                    .build());
        }
        recipeFoodItemRepository.saveAll(itemsToSave);

        if (request.steps() != null) {
            List<RecipeStep> stepsToSave = new ArrayList<>();
            int num = 1;
            for (String text : request.steps()) {
                if (text != null && !text.trim().isEmpty()) {
                    stepsToSave.add(RecipeStep.builder()
                            .recipe(savedRecipe)
                            .stepNumber(num++)
                            .description(text.trim())
                            .build());
                }
            }
            if (!stepsToSave.isEmpty()) {
                recipeStepRepository.saveAll(stepsToSave);
            }
        }

        return toResponse(savedRecipe);
    }

    @Transactional
    public void delete(UUID userId, UUID recipeId) {
        Recipe recipe = recipeRepository.findActiveByIdAndUserWithNutrition(recipeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found"));
        recipe.setDeletedAt(LocalDateTime.now());
        recipeRepository.save(recipe);
    }

    @Transactional
    public FoodLogResponse logRecipe(UUID userId, UUID recipeId, LogRecipeRequest request) {
        FoodLogService.rejectFarFutureDate(request.date());

        Recipe recipe = recipeRepository.findActiveByIdAndUserWithNutrition(recipeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        NutritionProfile profile = recipe.getNutritionProfile();
        NutritionMacros macros = profile.getMacros();
        BigDecimal qty = scale(request.servings());

        BigDecimal calories = multiply(macros.getCaloriesKcal(), qty);
        BigDecimal protein = multiply(macros.getProteinG(), qty);
        BigDecimal carbs = multiply(macros.getCarbsG(), qty);
        BigDecimal fat = multiply(macros.getFatG(), qty);
        BigDecimal fiber = multiply(macros.getFiberG(), qty);

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("foodName", recipe.getName());
        snapshot.put("recipeId", recipe.getId().toString());
        snapshot.put("referenceQuantity", profile.getReferenceQuantity());
        snapshot.put("referenceUnit", profile.getReferenceUnit());
        snapshot.put("quantity", qty);
        snapshot.put("caloriesKcal", calories);
        snapshot.put("proteinG", protein);
        snapshot.put("carbsG", carbs);
        snapshot.put("fatG", fat);
        snapshot.put("fiberG", fiber);

        String snapshotJson;
        try {
            snapshotJson = objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize recipe log snapshot", e);
        }

        DailyFoodLog saved = dailyFoodLogRepository.save(DailyFoodLog.builder()
                .user(user)
                .date(request.date())
                .mealType(request.mealType())
                .isQuickAdd(false)
                .recipe(recipe)
                .nutritionProfile(profile)
                .quantity(qty)
                .calories(calories)
                .proteinG(protein)
                .carbsG(carbs)
                .fatG(fat)
                .fiberG(fiber)
                .nutritionSnapshot(snapshotJson)
                .build());

        return new FoodLogResponse(
                saved.getId(),
                saved.getDate(),
                saved.getMealType(),
                false,
                null,
                recipe.getName(),
                qty,
                profile.getReferenceQuantity(),
                profile.getReferenceUnit(),
                calories,
                protein,
                carbs,
                fat,
                fiber,
                saved.getCreatedAt()
        );
    }

    private RecipeResponse toResponse(Recipe recipe) {
        NutritionMacros m = recipe.getNutritionProfile() != null ? recipe.getNutritionProfile().getMacros() : null;
        MacroPerServing perServing = m == null
                ? new MacroPerServing(ZERO, ZERO, ZERO, ZERO, ZERO)
                : new MacroPerServing(scale(m.getCaloriesKcal()), scale(m.getProteinG()), scale(m.getCarbsG()), scale(m.getFatG()), scale(m.getFiberG()));

        List<RecipeIngredientResponse> ingredients = recipeFoodItemRepository.findByRecipeIdWithFood(recipe.getId())
                .stream()
                .map(rfi -> {
                    FoodItem f = rfi.getFoodItem();
                    NutritionProfile np = f.getNutritionProfile();
                    BigDecimal rowKcal = multiply(np.getMacros().getCaloriesKcal(), rfi.getServings());
                    return new RecipeIngredientResponse(
                            f.getId(), f.getName(), scale(rfi.getServings()),
                            np.getReferenceQuantity(), np.getReferenceUnit(), rowKcal
                    );
                })
                .toList();

        List<String> steps = recipeStepRepository.findByRecipeIdOrderByStepNumberAsc(recipe.getId())
                .stream()
                .map(RecipeStep::getDescription)
                .toList();

        List<String> tags = recipe.getDietaryTags() == null || recipe.getDietaryTags().isBlank()
                ? List.of()
                : Arrays.stream(recipe.getDietaryTags().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();

        return new RecipeResponse(
                recipe.getId(),
                recipe.getName(),
                recipe.getMealType(),
                recipe.getPrepTimeMinutes(),
                recipe.getCookTimeMinutes(),
                recipe.getServings(),
                recipe.getDifficulty(),
                tags,
                perServing,
                ingredients,
                steps,
                recipe.getCreatedAt()
        );
    }

    private static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal multiply(BigDecimal a, BigDecimal b) {
        return a.multiply(b).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal divide(BigDecimal total, BigDecimal divisor) {
        return total.divide(divisor, 2, RoundingMode.HALF_UP);
    }
}
