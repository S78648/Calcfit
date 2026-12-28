package com.calorie.management;

import com.calorie.management.dto.CreateRecipeRequest;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.dto.LogRecipeRequest;
import com.calorie.management.dto.RecipeResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.Recipe;
import com.calorie.management.entity.User;
import com.calorie.management.enums.MealTypeEnum;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.NutritionProfileRepository;
import com.calorie.management.repository.RecipeFoodItemRepository;
import com.calorie.management.repository.RecipeRepository;
import com.calorie.management.repository.RecipeStepRepository;
import com.calorie.management.repository.UserRepository;
import com.calorie.management.service.RecipeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

    @Mock private RecipeRepository recipeRepository;
    @Mock private RecipeFoodItemRepository recipeFoodItemRepository;
    @Mock private RecipeStepRepository recipeStepRepository;
    @Mock private FoodItemRepository foodItemRepository;
    @Mock private NutritionProfileRepository nutritionProfileRepository;
    @Mock private DailyFoodLogRepository dailyFoodLogRepository;
    @Mock private UserRepository userRepository;

    private RecipeService recipeService;

    @BeforeEach
    void setUp() {
        recipeService = new RecipeService(
                recipeRepository, recipeFoodItemRepository, recipeStepRepository,
                foodItemRepository, nutritionProfileRepository, dailyFoodLogRepository,
                userRepository, new ObjectMapper().findAndRegisterModules()
        );
    }

    private FoodItem food(String name, String kcal, String p, String c, String f, String fib) {
        NutritionMacros m = NutritionMacros.builder()
                .caloriesKcal(new BigDecimal(kcal)).proteinG(new BigDecimal(p))
                .carbsG(new BigDecimal(c)).fatG(new BigDecimal(f)).fiberG(new BigDecimal(fib))
                .build();
        NutritionProfile np = NutritionProfile.builder()
                .id(UUID.randomUUID()).referenceQuantity(new BigDecimal("100.00")).referenceUnit("g").macros(m)
                .build();
        return FoodItem.builder().id(UUID.randomUUID()).name(name).nutritionProfile(np).build();
    }

    @Test
    void createComputesPerServingMacrosServerSide() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).build();
        FoodItem rice = food("Rice", "200.00", "4.00", "44.00", "0.50", "1.00");
        FoodItem dal = food("Dal", "220.00", "12.00", "28.00", "6.00", "6.00");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(foodItemRepository.findVisibleByIdWithNutrition(rice.getId(), userId)).thenReturn(Optional.of(rice));
        when(foodItemRepository.findVisibleByIdWithNutrition(dal.getId(), userId)).thenReturn(Optional.of(dal));
        when(nutritionProfileRepository.save(any(NutritionProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(inv -> {
            Recipe r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });
        when(recipeFoodItemRepository.findByRecipeIdWithFood(any())).thenReturn(List.of());
        when(recipeStepRepository.findByRecipeIdOrderByStepNumberAsc(any())).thenReturn(List.of());

        // Total: 200*1 + 220*2 = 640 kcal across 2 servings -> 320 kcal/serving
        CreateRecipeRequest req = new CreateRecipeRequest(
                "Dal Rice Bowl", MealTypeEnum.LUNCH, 10, 20, 2, "EASY",
                List.of("High Protein", "High Fiber"),
                List.of(
                        new CreateRecipeRequest.IngredientInput(rice.getId(), BigDecimal.ONE),
                        new CreateRecipeRequest.IngredientInput(dal.getId(), new BigDecimal("2"))
                ),
                List.of("Cook rice", "  ", "Serve with dal")
        );

        RecipeResponse res = recipeService.create(userId, req);

        assertEquals("Dal Rice Bowl", res.name());
        assertEquals(new BigDecimal("320.00"), res.perServing().caloriesKcal());
        assertEquals(new BigDecimal("14.00"), res.perServing().proteinG());
        assertEquals(List.of("High Protein", "High Fiber"), res.dietaryTags());
        verify(recipeFoodItemRepository).saveAll(any());
        verify(recipeStepRepository).saveAll(any());
    }

    @Test
    void deleteSoftDeletesOwnedRecipeAndRejectsOtherUser() {
        UUID ownerId = UUID.randomUUID();
        UUID recipeId = UUID.randomUUID();
        Recipe recipe = Recipe.builder().id(recipeId).name("Test").build();

        when(recipeRepository.findActiveByIdAndUserWithNutrition(recipeId, ownerId)).thenReturn(Optional.of(recipe));
        recipeService.delete(ownerId, recipeId);
        assertNotNull(recipe.getDeletedAt());
        verify(recipeRepository).save(recipe);

        UUID attackerId = UUID.randomUUID();
        when(recipeRepository.findActiveByIdAndUserWithNutrition(recipeId, attackerId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> recipeService.delete(attackerId, recipeId));
    }

    @Test
    void logRecipeScalesPerServingMacrosAndBlocksFutureDates() {
        UUID userId = UUID.randomUUID();
        UUID recipeId = UUID.randomUUID();
        assertThrows(InvalidRequestException.class, () ->
                recipeService.logRecipe(userId, recipeId, new LogRecipeRequest(MealTypeEnum.DINNER, LocalDate.now().plusDays(4), BigDecimal.ONE)));

        FoodItem base = food("Bowl", "300.00", "20.00", "30.00", "10.00", "5.00");
        Recipe recipe = Recipe.builder()
                .id(recipeId).name("Protein Bowl").nutritionProfile(base.getNutritionProfile())
                .build();

        when(recipeRepository.findActiveByIdAndUserWithNutrition(recipeId, userId)).thenReturn(Optional.of(recipe));
        when(userRepository.findById(userId)).thenReturn(Optional.of(User.builder().id(userId).build()));
        when(dailyFoodLogRepository.save(any(DailyFoodLog.class))).thenAnswer(inv -> {
            DailyFoodLog l = inv.getArgument(0);
            l.setId(77L);
            return l;
        });

        FoodLogResponse logged = recipeService.logRecipe(
                userId, recipeId, new LogRecipeRequest(MealTypeEnum.LUNCH, LocalDate.now(), new BigDecimal("1.5"))
        );

        assertEquals(77L, logged.id());
        assertEquals("Protein Bowl", logged.foodName());
        assertEquals(new BigDecimal("450.00"), logged.caloriesKcal());
        assertEquals(new BigDecimal("30.00"), logged.proteinG());
    }
}
