package com.calorie.management;

import com.calorie.management.dto.CreateFoodLogRequest;
import com.calorie.management.dto.DailyFoodLogListResponse;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.User;
import com.calorie.management.enums.MealTypeEnum;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.UserRepository;
import com.calorie.management.service.FoodLogService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
class FoodLogServiceTest {

    @Mock
    private DailyFoodLogRepository dailyFoodLogRepository;

    @Mock
    private FoodItemRepository foodItemRepository;

    @Mock
    private UserRepository userRepository;

    private ObjectMapper objectMapper;
    private FoodLogService foodLogService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        foodLogService = new FoodLogService(
                dailyFoodLogRepository,
                foodItemRepository,
                userRepository,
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
        LocalDate date = LocalDate.of(2026, 12, 24);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(foodItemRepository.findActiveByIdWithNutrition(food.getId())).thenReturn(Optional.of(food));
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
    void createRejectsMissingOrSoftDeletedFood() {
        UUID userId = UUID.randomUUID();
        UUID foodId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(User.builder().id(userId).build()));
        when(foodItemRepository.findActiveByIdWithNutrition(foodId)).thenReturn(Optional.empty());

        CreateFoodLogRequest req = new CreateFoodLogRequest(
                foodId, MealTypeEnum.SNACK, BigDecimal.ONE, LocalDate.of(2026, 12, 24)
        );

        assertThrows(ResourceNotFoundException.class, () -> foodLogService.create(userId, req));
        verify(dailyFoodLogRepository, never()).save(any());
    }

    @Test
    void getByDateSumsServerSnapshotsAndHandlesDeletedFoodNameFallback() {
        UUID userId = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 12, 24);
        NutritionProfile profile = NutritionProfile.builder()
                .referenceQuantity(new BigDecimal("100.00"))
                .referenceUnit("g")
                .build();

        DailyFoodLog log1 = DailyFoodLog.builder()
                .id(1L).date(date).mealType(MealTypeEnum.BREAKFAST)
                .nutritionProfile(profile).foodItem(paneer())
                .quantity(new BigDecimal("1.00"))
                .calories(new BigDecimal("220.00")).proteinG(new BigDecimal("18.50"))
                .carbsG(new BigDecimal("3.20")).fatG(new BigDecimal("14.80")).fiberG(new BigDecimal("0.00"))
                .nutritionSnapshot("{}")
                .build();

        DailyFoodLog log2 = DailyFoodLog.builder()
                .id(2L).date(date).mealType(MealTypeEnum.DINNER)
                .nutritionProfile(profile).foodItem(null)
                .quantity(new BigDecimal("0.50"))
                .calories(new BigDecimal("105.00")).proteinG(new BigDecimal("5.60"))
                .carbsG(new BigDecimal("13.25")).fatG(new BigDecimal("3.20")).fiberG(new BigDecimal("3.10"))
                .nutritionSnapshot("{\"foodName\":\"Yellow Dal Tadka\"}")
                .build();

        when(dailyFoodLogRepository.findByUserIdAndDateWithDetails(userId, date))
                .thenReturn(List.of(log1, log2));

        DailyFoodLogListResponse res = foodLogService.getByDate(userId, date);

        assertEquals(2, res.entries().size());
        assertEquals("Yellow Dal Tadka", res.entries().get(1).foodName());
        assertEquals(new BigDecimal("325.00"), res.totals().caloriesKcal());
        assertEquals(new BigDecimal("24.10"), res.totals().proteinG());
        assertEquals(new BigDecimal("16.45"), res.totals().carbsG());
        assertEquals(new BigDecimal("18.00"), res.totals().fatG());
        assertEquals(new BigDecimal("3.10"), res.totals().fiberG());
    }

    @Test
    void deleteByOtherUserReturnsNotFoundWithoutDeleting() {
        UUID attackerId = UUID.randomUUID();
        when(dailyFoodLogRepository.findByIdAndUserId(42L, attackerId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> foodLogService.delete(attackerId, 42L));
        verify(dailyFoodLogRepository, never()).delete(any());
    }

    @Test
    void deleteOwnedEntryRemovesIt() {
        UUID ownerId = UUID.randomUUID();
        DailyFoodLog existing = DailyFoodLog.builder().id(42L).build();
        when(dailyFoodLogRepository.findByIdAndUserId(42L, ownerId)).thenReturn(Optional.of(existing));

        foodLogService.delete(ownerId, 42L);

        verify(dailyFoodLogRepository).delete(existing);
    }
}
