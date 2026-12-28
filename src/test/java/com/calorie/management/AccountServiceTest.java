package com.calorie.management;

import com.calorie.management.auth.refresh.RefreshTokenRepository;
import com.calorie.management.dto.AccountExportResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.DailyWaterLog;
import com.calorie.management.entity.User;
import com.calorie.management.entity.UserProfile;
import com.calorie.management.entity.UserWeightLog;
import com.calorie.management.enums.MealTypeEnum;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.*;
import com.calorie.management.service.AccountService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
class AccountServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private DailyFoodLogRepository foodLogRepository;
    @Mock private DailyWaterLogRepository waterLogRepository;
    @Mock private UserWeightLogRepository weightLogRepository;
    @Mock private UserTargetHistoryRepository targetHistoryRepository;
    @Mock private FoodItemRepository foodItemRepository;
    @Mock private RecipeRepository recipeRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void exportDataAggregatesAllUserRecords() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("qa@calcfit.app").build();
        UserProfile profile = UserProfile.builder().fullName("QA User").age(26).build();
        DailyFoodLog foodLog = DailyFoodLog.builder()
                .id(1L).date(LocalDate.now()).mealType(MealTypeEnum.LUNCH).isQuickAdd(true)
                .customName("Chai").quantity(BigDecimal.ONE).calories(new BigDecimal("120.00"))
                .proteinG(new BigDecimal("4.00")).carbsG(new BigDecimal("16.00"))
                .fatG(new BigDecimal("4.00")).fiberG(BigDecimal.ZERO)
                .build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(foodLogRepository.findAllByUserIdWithNames(userId)).thenReturn(List.of(foodLog));
        when(waterLogRepository.findByUserIdOrderByDateAscIdAsc(userId))
                .thenReturn(List.of(DailyWaterLog.builder().id(2L).date(LocalDate.now()).amountMl(250).build()));
        when(weightLogRepository.findByUserIdOrderByDateAsc(userId))
                .thenReturn(List.of(UserWeightLog.builder().id(3L).date(LocalDate.now()).weightKg(new BigDecimal("73.50")).build()));
        when(targetHistoryRepository.findByUserIdOrderByEffectiveDateAsc(userId)).thenReturn(List.of());
        when(foodItemRepository.findCustomByUserWithNutrition(eq(userId), any(Pageable.class))).thenReturn(List.of());
        when(recipeRepository.findActiveByUserWithNutrition(userId)).thenReturn(List.of());

        AccountExportResponse res = accountService.exportData(userId);

        assertEquals("qa@calcfit.app", res.user().email());
        assertEquals("QA User", res.user().fullName());
        assertEquals(1, res.foodLogs().size());
        assertEquals("Chai", res.foodLogs().get(0).foodName());
        assertEquals(1, res.waterLogs().size());
        assertEquals(1, res.weightLogs().size());
    }

    @Test
    void deleteAccountRemovesRefreshTokensAndUser() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("qa@calcfit.app").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        accountService.deleteAccount(userId);

        verify(refreshTokenRepository).deleteByUserId(userId);
        verify(userRepository).delete(user);
    }

    @Test
    void deleteAccountThrowsWhenUserMissing() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> accountService.deleteAccount(userId));
        verify(userRepository, never()).delete(any());
    }
}
