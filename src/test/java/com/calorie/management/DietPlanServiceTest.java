package com.calorie.management;

import com.calorie.management.dto.DietPlanResponse;
import com.calorie.management.dto.GroceryListResponse;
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
import com.calorie.management.service.DietPlanService;
import com.calorie.management.service.TargetHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DietPlanServiceTest {

    @Mock private DietPlanRepository dietPlanRepository;
    @Mock private DietPlanMealRepository dietPlanMealRepository;
    @Mock private FoodItemRepository foodItemRepository;
    @Mock private UserRepository userRepository;
    @Mock private TargetHistoryService targetHistoryService;

    @InjectMocks
    private DietPlanService dietPlanService;

    private FoodItem food(String name, String kcal, String p) {
        NutritionMacros m = NutritionMacros.builder()
                .caloriesKcal(new BigDecimal(kcal)).proteinG(new BigDecimal(p))
                .carbsG(new BigDecimal("25.00")).fatG(new BigDecimal("6.00")).fiberG(new BigDecimal("3.00"))
                .build();
        NutritionProfile np = NutritionProfile.builder()
                .id(UUID.randomUUID()).referenceQuantity(new BigDecimal("100.00")).referenceUnit("g").macros(m)
                .build();
        return FoodItem.builder().id(UUID.randomUUID()).name(name).nutritionProfile(np).build();
    }

    @Test
    void generateCreatesTargetMatched4MealPlanExcludingUltraLowKcal() {
        UUID userId = UUID.randomUUID();
        LocalDate date = LocalDate.now();
        List<FoodItem> catalog = List.of(
                food("Oatmeal with Milk", "260.00", "9.50"),
                food("Yellow Dal Tadka", "210.00", "11.20"),
                food("Moong Dal Khichdi", "245.00", "10.50"),
                food("Roasted Almonds", "164.00", "6.00"),
                food("Green Tea (Unsweetened)", "2.00", "0.00")
        );

        when(dietPlanRepository.findByUserIdAndDate(userId, date)).thenReturn(Optional.empty());
        when(userRepository.findById(userId)).thenReturn(Optional.of(User.builder().id(userId).build()));
        when(foodItemRepository.findActiveWithNutrition(any(Pageable.class))).thenReturn(catalog);
        when(targetHistoryService.resolveForDate(userId, date)).thenReturn(
                new UserTargetResponse(
                        new BigDecimal("2000.00"), new BigDecimal("140.00"), new BigDecimal("220.00"),
                        new BigDecimal("60.00"), new BigDecimal("30.00"), new BigDecimal("2500.00")
                )
        );
        when(dietPlanRepository.save(any(DietPlan.class))).thenAnswer(inv -> {
            DietPlan p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        List<DietPlanMeal> savedMeals = new ArrayList<>();
        when(dietPlanMealRepository.saveAll(any())).thenAnswer(inv -> {
            Iterable<DietPlanMeal> it = inv.getArgument(0);
            it.forEach(savedMeals::add);
            return savedMeals;
        });
        when(dietPlanMealRepository.findByDietPlanIdWithFood(any())).thenReturn(savedMeals);

        DietPlanResponse res = dietPlanService.getOrGenerate(userId, date);

        assertEquals(4, res.meals().size());
        assertTrue(res.meals().stream().noneMatch(m -> m.name().contains("Green Tea")));
        // Should be realistically scaled near 2000 kcal (NOT 879 kcal!)
        assertTrue(res.plannedCaloriesKcal().compareTo(new BigDecimal("1600.00")) > 0);
        assertTrue(res.plannedCaloriesKcal().compareTo(new BigDecimal("2400.00")) < 0);
    }

    @Test
    void getSwapsExcludesCurrentFoodAndScalesAlternatives() {
        UUID userId = UUID.randomUUID();
        UUID mealId = UUID.randomUUID();
        FoodItem current = food("Yellow Dal Tadka", "210.00", "11.20");
        FoodItem alt1 = food("Moong Dal Cheela", "180.00", "11.50");
        FoodItem alt2 = food("Paneer Bhurji", "295.00", "19.00");

        DietPlan plan = DietPlan.builder().id(UUID.randomUUID()).date(LocalDate.now()).calorieTarget(new BigDecimal("2000")).build();
        DietPlanMeal meal = DietPlanMeal.builder()
                .id(mealId).dietPlan(plan).mealType(MealTypeEnum.LUNCH)
                .foodItem(current).suggestedQuantity(new BigDecimal("2.00"))
                .build();

        when(dietPlanMealRepository.findByIdAndUserIdWithFood(mealId, userId)).thenReturn(Optional.of(meal));
        when(foodItemRepository.findActiveWithNutrition(any(Pageable.class))).thenReturn(List.of(current, alt1, alt2));

        List<MealSwapOptionResponse> swaps = dietPlanService.getSwaps(userId, mealId);

        assertEquals(2, swaps.size());
        assertTrue(swaps.stream().noneMatch(s -> s.foodItemId().equals(current.getId())));
    }

    @Test
    void swapMealUpdatesDbAndMarksPlanUserEditedAndBlocksIdor() {
        UUID attackerId = UUID.randomUUID();
        UUID mealId = UUID.randomUUID();
        when(dietPlanMealRepository.findByIdAndUserIdWithFood(mealId, attackerId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () ->
                dietPlanService.swapMeal(attackerId, mealId, new SwapDietPlanMealRequest(UUID.randomUUID(), BigDecimal.ONE)));

        UUID ownerId = UUID.randomUUID();
        FoodItem oldFood = food("Dal", "200.00", "10.00");
        FoodItem newFood = food("Paneer", "250.00", "18.00");
        DietPlan plan = DietPlan.builder()
                .id(UUID.randomUUID()).date(LocalDate.now()).calorieTarget(new BigDecimal("2000.00"))
                .createdBy(CreatedByEnum.SYSTEM)
                .build();
        DietPlanMeal meal = DietPlanMeal.builder()
                .id(mealId).dietPlan(plan).mealType(MealTypeEnum.DINNER)
                .foodItem(oldFood).suggestedQuantity(new BigDecimal("2.00"))
                .build();

        when(dietPlanMealRepository.findByIdAndUserIdWithFood(mealId, ownerId)).thenReturn(Optional.of(meal));
        when(foodItemRepository.findActiveByIdWithNutrition(newFood.getId())).thenReturn(Optional.of(newFood));
        when(dietPlanMealRepository.findByDietPlanIdWithFood(plan.getId())).thenReturn(new ArrayList<>(List.of(meal)));

        DietPlanResponse updated = dietPlanService.swapMeal(ownerId, mealId, new SwapDietPlanMealRequest(newFood.getId(), new BigDecimal("1.50")));

        assertEquals(CreatedByEnum.USER, updated.createdBy());
        assertEquals(newFood.getId(), updated.meals().get(0).foodItemId());
        assertEquals(new BigDecimal("1.50"), updated.meals().get(0).suggestedQuantity());
    }

    @Test
    void regenerateWithVegAndHighProteinFiltersRespectCatalogAttributes() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).build();
        FoodItem chicken = food("Grilled Chicken Breast", "165.00", "31.00");
        FoodItem egg = food("Boiled Egg", "78.00", "6.30");
        FoodItem paneer = food("Paneer Bhurji", "295.00", "19.00");
        FoodItem dal = food("Yellow Dal Tadka", "210.00", "11.20");
        FoodItem poha = food("Poha", "250.00", "5.80");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(dietPlanRepository.findByUserIdAndDate(eq(userId), any())).thenReturn(Optional.empty());
        when(foodItemRepository.findActiveWithNutrition(any(Pageable.class)))
                .thenReturn(List.of(chicken, egg, paneer, dal, poha));
        when(dietPlanRepository.save(any(DietPlan.class))).thenAnswer(inv -> {
            DietPlan p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });
        when(dietPlanMealRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<List<DietPlanMeal>> mealsCaptor = org.mockito.ArgumentCaptor.forClass(List.class);

        dietPlanService.regenerate(userId, LocalDate.now(), "VEG");
        dietPlanService.regenerate(userId, LocalDate.now().plusDays(1), "HIGH_PROTEIN");

        verify(dietPlanMealRepository, times(2)).saveAll(mealsCaptor.capture());
        List<DietPlanMeal> vegMeals = mealsCaptor.getAllValues().get(0);
        List<DietPlanMeal> hpMeals = mealsCaptor.getAllValues().get(1);

        assertTrue(vegMeals.stream().noneMatch(m -> {
            String n = m.getFoodItem().getName().toLowerCase();
            return n.contains("chicken") || n.contains("egg");
        }));
        assertTrue(hpMeals.stream().allMatch(m ->
                m.getFoodItem().getNutritionProfile().getMacros().getProteinG().compareTo(new BigDecimal("10.00")) >= 0
        ));

        assertThrows(InvalidRequestException.class,
                () -> dietPlanService.regenerate(userId, LocalDate.now(), "KETO"));
    }

    @Test
    void getGroceryListAggregatesDuplicateFoodsAcrossDays() {
        UUID userId = UUID.randomUUID();
        LocalDate start = LocalDate.now();
        FoodItem dal = food("Yellow Dal Tadka", "210.00", "11.20");
        DietPlan p1 = DietPlan.builder().id(UUID.randomUUID()).date(start).calorieTarget(new BigDecimal("2000.00"))
                .createdBy(CreatedByEnum.SYSTEM).build();
        DietPlan p2 = DietPlan.builder().id(UUID.randomUUID()).date(start.plusDays(1)).calorieTarget(new BigDecimal("2000.00"))
                .createdBy(CreatedByEnum.SYSTEM).build();
        DietPlanMeal m1 = DietPlanMeal.builder().id(UUID.randomUUID()).dietPlan(p1)
                .mealType(MealTypeEnum.LUNCH).foodItem(dal).suggestedQuantity(new BigDecimal("1.50")).build();
        DietPlanMeal m2 = DietPlanMeal.builder().id(UUID.randomUUID()).dietPlan(p2)
                .mealType(MealTypeEnum.DINNER).foodItem(dal).suggestedQuantity(new BigDecimal("2.00")).build();

        when(dietPlanRepository.findByUserIdAndDate(userId, start)).thenReturn(Optional.of(p1));
        when(dietPlanRepository.findByUserIdAndDate(userId, start.plusDays(1))).thenReturn(Optional.of(p2));
        when(dietPlanMealRepository.findByDietPlanIdWithFood(p1.getId())).thenReturn(new ArrayList<>(List.of(m1)));
        when(dietPlanMealRepository.findByDietPlanIdWithFood(p2.getId())).thenReturn(new ArrayList<>(List.of(m2)));

        GroceryListResponse res = dietPlanService.getGroceryList(userId, start, 2);

        assertEquals(1, res.totalItems());
        assertEquals(2, res.items().get(0).occurrences());
        assertEquals(new BigDecimal("3.50"), res.items().get(0).totalServings());
        assertEquals(new BigDecimal("735.00"), res.items().get(0).totalCaloriesKcal());
    }
}
