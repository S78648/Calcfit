package com.calorie.management;

import com.calorie.management.dto.UserTargetResponse;
import com.calorie.management.entity.UserTarget;
import com.calorie.management.entity.UserTargetHistory;
import com.calorie.management.repository.UserTargetHistoryRepository;
import com.calorie.management.repository.UserTargetRepository;
import com.calorie.management.service.TargetHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TargetHistoryServiceTest {

    @Mock private UserTargetHistoryRepository historyRepository;
    @Mock private UserTargetRepository targetRepository;

    @InjectMocks
    private TargetHistoryService targetHistoryService;

    @Test
    void resolveForDatePrefersHistoricalSnapshot() {
        UUID userId = UUID.randomUUID();
        LocalDate past = LocalDate.now().minusDays(7);
        when(historyRepository.findFirstByUserIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(userId, past))
                .thenReturn(Optional.of(UserTargetHistory.builder()
                        .targetCalories(new BigDecimal("1800.00"))
                        .targetProteinGrams(new BigDecimal("140.00"))
                        .targetCarbsGrams(new BigDecimal("180.00"))
                        .targetFatGrams(new BigDecimal("55.00"))
                        .targetFiberGrams(new BigDecimal("30.00"))
                        .targetWaterMl(new BigDecimal("2500.00"))
                        .build()));

        UserTargetResponse res = targetHistoryService.resolveForDate(userId, past);

        assertNotNull(res);
        assertEquals(new BigDecimal("1800.00"), res.caloriesKcal());
        verifyNoInteractions(targetRepository);
    }

    @Test
    void resolveForDateFallsBackToCurrentTargetWhenNoSnapshotExists() {
        UUID userId = UUID.randomUUID();
        LocalDate past = LocalDate.now().minusDays(30);
        when(historyRepository.findFirstByUserIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(userId, past))
                .thenReturn(Optional.empty());
        when(targetRepository.findById(userId))
                .thenReturn(Optional.of(UserTarget.builder()
                        .targetCalories(new BigDecimal("2200.00"))
                        .targetProteinGrams(new BigDecimal("150.00"))
                        .targetCarbsGrams(new BigDecimal("250.00"))
                        .targetFatGrams(new BigDecimal("65.00"))
                        .targetFiberGrams(new BigDecimal("32.00"))
                        .targetWaterMl(new BigDecimal("2600.00"))
                        .build()));

        UserTargetResponse res = targetHistoryService.resolveForDate(userId, past);

        assertNotNull(res);
        assertEquals(new BigDecimal("2200.00"), res.caloriesKcal());
    }
}
