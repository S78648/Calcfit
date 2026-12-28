package com.calorie.management;

import com.calorie.management.dto.CopyFoodLogsRequest;
import com.calorie.management.dto.CopyFoodLogsResponse;
import com.calorie.management.dto.CreateFoodLogRequest;
import com.calorie.management.dto.DailyFoodLogListResponse;
import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.dto.QuickAddFoodLogRequest;
import com.calorie.management.dto.UpdateFoodLogRequest;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.User;
import com.calorie.management.enums.MealTypeEnum;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.UserRepository;
import com.calorie.management.service.FoodLogService;
import com.calorie.management.service.TargetHistoryService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FoodLogServiceTest {

    @Mock
    private DailyFoodLogRepository dailyFoodLogRepository;

    @Mock
    private FoodItemRepository foodItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TargetHistoryService targetHistoryService;

    private ObjectMapper objectMapper;
    private FoodLogService foodLogService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        foodLogService = new FoodLogService(
                dailyFoodLogRepository,
                foodItemRepository,
                userRepository,
                targetHistoryService,
                objectMapper
        );
    }

    private FoodItem paneer() {
        NutritionMacros macros = NutritionMacros.builder()
                .caloriesKcal(new BigDecimal("220.00"))
                .proteinG(new BigDecimal("18.50"))
                .carbsG(new BigDecimal("3.20"))
                .fatG(new BigDecimal("14.80"))
                .fiberG(new BigDecimal("0.00"))
                .build();
        NutritionProfile profile = NutritionProfile.builder()
                .id(UUID.randomUUID())
                .referenceQuantity(new BigDecimal("100.00"))
                .referenceUnit("g")
                .macros(macros)
                .build();
        return FoodItem.builder()
                .id(UUID.randomUUID())
                .name("Paneer (Low-Fat)")
                .servingSize(new BigDecimal("100.00"))
                .nutritionProfile(profile)
                .build();
    }

    @Test
    void createScalesMacrosWithHalfUpRoundingAndWritesSnapshotJson() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("qa@calcfit.test").build();
        FoodItem food = paneer();
        LocalDate date = LocalDate.now();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(foodItemRepository.findVisibleByIdWithNutrition(food.getId(), userId)).thenReturn(Optional.of(food));
        when(dailyFoodLogRepository.save(any(DailyFoodLog.class))).thenAnswer(inv -> {
            DailyFoodLog saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        CreateFoodLogRequest req = new CreateFoodLogRequest(
                food.getId(), MealTypeEnum.LUNCH, new BigDecimal("1.5"), date
        );

        FoodLogResponse res = foodLogService.create(userId, req);

        assertEquals(99L, res.id());
        assertFalse(res.isQuickAdd());
        assertEquals(new BigDecimal("330.00"), res.caloriesKcal());
        assertEquals(new BigDecimal("27.75"), res.proteinG());
        assertEquals(new BigDecimal("4.80"), res.carbsG());
        assertEquals(new BigDecimal("22.20"), res.fatG());
        assertEquals(new BigDecimal("0.00"), res.fiberG());
        assertEquals(MealTypeEnum.LUNCH, res.mealType());

        ArgumentCaptor<DailyFoodLog> captor = ArgumentCaptor.forClass(DailyFoodLog.class);
        verify(dailyFoodLogRepository).save(captor.capture());
        JsonNode json = objectMapper.readTree(captor.getValue().getNutritionSnapshot());
        assertEquals("Paneer (Low-Fat)", json.get("foodName").asText());
        assertEquals("g", json.get("referenceUnit").asText());
        assertEquals(330.0, json.get("caloriesKcal").asDouble());
    }

    @Test
    void createRejectsFarFutureDate() {
        CreateFoodLogRequest req = new CreateFoodLogRequest(
                UUID.randomUUID(), MealTypeEnum.LUNCH, BigDecimal.ONE, LocalDate.now().plusDays(5)
        );
        assertThrows(InvalidRequestException.class, () -> foodLogService.create(UUID.randomUUID(), req));
        verifyNoInteractions(dailyFoodLogRepository);
    }

    @Test
    void quickAddCreatesStandaloneEntryWithDefaultsForOptionalMacros() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("qa@calcfit.test").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(dailyFoodLogRepository.save(any(DailyFoodLog.class))).thenAnswer(inv -> {
            DailyFoodLog saved = inv.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        QuickAddFoodLogRequest req = new QuickAddFoodLogRequest(
                "  Masala Chai  ", MealTypeEnum.SNACK, LocalDate.now(),
                new BigDecimal("120"), new BigDecimal("3"), null, null, null
        );

        FoodLogResponse res = foodLogService.quickAdd(userId, req);

        assertTrue(res.isQuickAdd());
        assertEquals("Masala Chai", res.foodName());
        assertNull(res.foodItemId());
        assertEquals(new BigDecimal("120.00"), res.caloriesKcal());
        assertEquals(new BigDecimal("3.00"), res.proteinG());
        assertEquals(new BigDecimal("0.00"), res.carbsG());
    }

    @Test
    void updateRecomputesCatalogEntryMacrosAndMealType() {
        UUID ownerId = UUID.randomUUID();
        FoodItem food = paneer();
        DailyFoodLog existing = DailyFoodLog.builder()
                .id(12L).date(LocalDate.now()).mealType(MealTypeEnum.BREAKFAST)
                .isQuickAdd(false).foodItem(food).nutritionProfile(food.getNutritionProfile())
                .quantity(new BigDecimal("1.00"))
                .calories(new BigDecimal("220.00")).proteinG(new BigDecimal("18.50"))
                .carbsG(new BigDecimal("3.20")).fatG(new BigDecimal("14.80")).fiberG(new BigDecimal("0.00"))
                .nutritionSnapshot("{}")
                .build();

        when(dailyFoodLogRepository.findByIdAndUserIdWithDetails(12L, ownerId)).thenReturn(Optional.of(existing));
        when(dailyFoodLogRepository.save(any(DailyFoodLog.class))).thenAnswer(inv -> inv.getArgument(0));

        FoodLogResponse res = foodLogService.update(ownerId, 12L, new UpdateFoodLogRequest(MealTypeEnum.DINNER, new BigDecimal("2")));

        assertEquals(MealTypeEnum.DINNER, res.mealType());
        assertEquals(new BigDecimal("440.00"), res.caloriesKcal());
        assertEquals(new BigDecimal("37.00"), res.proteinG());
    }

    @Test
    void updateRescalesQuickAddProportionally() {
        UUID ownerId = UUID.randomUUID();
        DailyFoodLog quick = DailyFoodLog.builder()
                .id(13L).date(LocalDate.now()).mealType(MealTypeEnum.SNACK)
                .isQuickAdd(true).customName("Samosa").quantity(new BigDecimal("1.00"))
                .calories(new BigDecimal("250.00")).proteinG(new BigDecimal("4.00"))
                .carbsG(new BigDecimal("30.00")).fatG(new BigDecimal("12.00")).fiberG(new BigDecimal("2.00"))
                .nutritionSnapshot("{}")
                .build();

        when(dailyFoodLogRepository.findByIdAndUserIdWithDetails(13L, ownerId)).thenReturn(Optional.of(quick));
        when(dailyFoodLogRepository.save(any(DailyFoodLog.class))).thenAnswer(inv -> inv.getArgument(0));

        FoodLogResponse res = foodLogService.update(ownerId, 13L, new UpdateFoodLogRequest(MealTypeEnum.LUNCH, new BigDecimal("2")));

        assertEquals(MealTypeEnum.LUNCH, res.mealType());
        assertEquals(new BigDecimal("500.00"), res.caloriesKcal());
        assertEquals(new BigDecimal("8.00"), res.proteinG());
    }

    @Test
    void updateByOtherUserThrowsNotFound() {
        UUID attackerId = UUID.randomUUID();
        when(dailyFoodLogRepository.findByIdAndUserIdWithDetails(12L, attackerId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                foodLogService.update(attackerId, 12L, new UpdateFoodLogRequest(MealTypeEnum.SNACK, BigDecimal.ONE)));
        verify(dailyFoodLogRepository, never()).save(any());
    }

    @Test
    void recentFoodsDeduplicatesAndRespectsOrder() {
        UUID userId = UUID.randomUUID();
        FoodItem a = paneer();
        FoodItem b = paneer();
        b.setId(UUID.randomUUID());
        b.setName("Yellow Dal Tadka");

        DailyFoodLog l1 = DailyFoodLog.builder().foodItem(a).build();
        DailyFoodLog l2 = DailyFoodLog.builder().foodItem(b).build();
        DailyFoodLog l3 = DailyFoodLog.builder().foodItem(a).build();

        when(dailyFoodLogRepository.findRecentCatalogLogsByUser(eq(userId), any(Pageable.class)))
                .thenReturn(List.of(l1, l2, l3));

        List<FoodItemResponse> recent = foodLogService.getRecentFoods(userId, 5);

        assertEquals(2, recent.size());
        assertEquals(a.getId(), recent.get(0).id());
        assertEquals(b.getId(), recent.get(1).id());
    }

    @Test
    void getByDateSumsServerSnapshotsIncludingQuickAdd() {
        UUID userId = UUID.randomUUID();
        LocalDate date = LocalDate.now();
        NutritionProfile profile = NutritionProfile.builder()
                .referenceQuantity(new BigDecimal("100.00"))
                .referenceUnit("g")
                .build();

        DailyFoodLog log1 = DailyFoodLog.builder()
                .id(1L).date(date).mealType(MealTypeEnum.BREAKFAST).isQuickAdd(false)
                .nutritionProfile(profile).foodItem(paneer())
                .quantity(new BigDecimal("1.00"))
                .calories(new BigDecimal("220.00")).proteinG(new BigDecimal("18.50"))
                .carbsG(new BigDecimal("3.20")).fatG(new BigDecimal("14.80")).fiberG(new BigDecimal("0.00"))
                .nutritionSnapshot("{}")
                .build();

        DailyFoodLog log2 = DailyFoodLog.builder()
                .id(2L).date(date).mealType(MealTypeEnum.SNACK).isQuickAdd(true)
                .customName("Masala Chai").quantity(new BigDecimal("1.00"))
                .calories(new BigDecimal("100.00")).proteinG(new BigDecimal("3.00"))
                .carbsG(new BigDecimal("12.00")).fatG(new BigDecimal("4.00")).fiberG(new BigDecimal("0.00"))
                .nutritionSnapshot("{}")
                .build();

        when(dailyFoodLogRepository.findByUserIdAndDateWithDetails(userId, date))
                .thenReturn(List.of(log1, log2));

        DailyFoodLogListResponse res = foodLogService.getByDate(userId, date);

        assertEquals(2, res.entries().size());
        assertEquals("Masala Chai", res.entries().get(1).foodName());
        assertTrue(res.entries().get(1).isQuickAdd());
        assertEquals(new BigDecimal("320.00"), res.totals().caloriesKcal());
    }

    @Test
    void deleteByOtherUserReturnsNotFoundWithoutDeleting() {
        UUID attackerId = UUID.randomUUID();
        when(dailyFoodLogRepository.findByIdAndUserId(42L, attackerId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> foodLogService.delete(attackerId, 42L));
        verify(dailyFoodLogRepository, never()).delete(any());
    }

    @Test
    void copyFiltersByMealTypeAndCopiesToTargetDate() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).build();
        LocalDate yesterday = LocalDate.now().minusDays(1);
        LocalDate today = LocalDate.now();

        DailyFoodLog breakfast = DailyFoodLog.builder()
                .id(1L).date(yesterday).mealType(MealTypeEnum.BREAKFAST).isQuickAdd(true)
                .customName("Poha").quantity(new BigDecimal("1.00"))
                .calories(new BigDecimal("250.00")).proteinG(new BigDecimal("6.00"))
                .carbsG(new BigDecimal("42.00")).fatG(new BigDecimal("6.00")).fiberG(new BigDecimal("3.00"))
                .nutritionSnapshot("{\"foodName\":\"Poha\"}")
                .build();
        DailyFoodLog dinner = DailyFoodLog.builder()
                .id(2L).date(yesterday).mealType(MealTypeEnum.DINNER).isQuickAdd(true)
                .customName("Khichdi").quantity(new BigDecimal("1.00"))
                .calories(new BigDecimal("245.00")).proteinG(new BigDecimal("10.50"))
                .carbsG(new BigDecimal("38.00")).fatG(new BigDecimal("5.20")).fiberG(new BigDecimal("4.80"))
                .nutritionSnapshot("{\"foodName\":\"Khichdi\"}")
                .build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(dailyFoodLogRepository.findByUserIdAndDateWithDetails(userId, yesterday))
                .thenReturn(List.of(breakfast, dinner));
        when(dailyFoodLogRepository.save(any(DailyFoodLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dailyFoodLogRepository.findByUserIdAndDateWithDetails(userId, today))
                .thenReturn(List.of());

        CopyFoodLogsResponse res = foodLogService.copy(
                userId, new CopyFoodLogsRequest(yesterday, today, MealTypeEnum.BREAKFAST)
        );

        assertEquals(1, res.copiedCount());
        ArgumentCaptor<DailyFoodLog> captor = ArgumentCaptor.forClass(DailyFoodLog.class);
        verify(dailyFoodLogRepository, times(1)).save(captor.capture());
        assertEquals(today, captor.getValue().getDate());
        assertEquals(MealTypeEnum.BREAKFAST, captor.getValue().getMealType());
        assertEquals("Poha", captor.getValue().getCustomName());
    }

    @Test
    void copyRejectsSameDateAndFutureTargetDate() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        LocalDate future = LocalDate.now().plusDays(3);

        assertThrows(InvalidRequestException.class,
                () -> foodLogService.copy(userId, new CopyFoodLogsRequest(today, today, null)));
        assertThrows(InvalidRequestException.class,
                () -> foodLogService.copy(userId, new CopyFoodLogsRequest(today, future, null)));
        verifyNoInteractions(dailyFoodLogRepository);
    }
}
