package com.calorie.management;

import com.calorie.management.dto.AnalyticsResponse;
import com.calorie.management.dto.UserTargetResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.DailyWaterLog;
import com.calorie.management.entity.UserWeightLog;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.DailyWaterLogRepository;
import com.calorie.management.repository.UserWeightLogRepository;
import com.calorie.management.service.AnalyticsService;
import com.calorie.management.service.TargetHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private DailyFoodLogRepository foodLogRepository;
    @Mock
    private DailyWaterLogRepository waterLogRepository;
    @Mock
    private UserWeightLogRepository weightLogRepository;
    @Mock
    private TargetHistoryService targetHistoryService;

    @InjectMocks
    private AnalyticsService analyticsService;

    private UserTargetResponse target(String kcal) {
        return new UserTargetResponse(
                new BigDecimal(kcal),
                new BigDecimal("140.00"),
                new BigDecimal("200.00"),
                new BigDecimal("60.00"),
                new BigDecimal("30.00"),
                new BigDecimal("2500.00")
        );
    }

    private DailyFoodLog log(LocalDate date, String kcal, String p, String c, String f, String fib) {
        return DailyFoodLog.builder()
                .date(date)
                .calories(new BigDecimal(kcal))
                .proteinG(new BigDecimal(p))
                .carbsG(new BigDecimal(c))
                .fatG(new BigDecimal(f))
                .fiberG(new BigDecimal(fib))
                .build();
    }

    @Test
    void computesAveragesAcrossLoggedDaysAdherenceStreaksAndWeightRate() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        LocalDate d1 = today.minusDays(1); // 1950 kcal -> within ±10% of 2000 (on target)
        LocalDate d2 = today.minusDays(2); // 2500 kcal -> outside ±10% of 2000 (off target)
        LocalDate d5 = today.minusDays(5);
        LocalDate d6 = today.minusDays(6);

        when(foodLogRepository.findByUserIdAndDateBetweenOrderByDateAsc(eq(userId), any(), eq(today)))
                .thenReturn(List.of(
                        log(d1, "1950.00", "130.00", "190.00", "60.00", "28.00"),
                        log(d2, "2500.00", "150.00", "260.00", "80.00", "22.00")
                ));
        when(waterLogRepository.findByUserIdAndDateBetweenOrderByDateAsc(eq(userId), any(), eq(today)))
                .thenReturn(List.of(
                        DailyWaterLog.builder().date(d1).amountMl(2000).build(),
                        DailyWaterLog.builder().date(d1).amountMl(500).build()
                ));
        // Streak of 2 preserved from yesterday even though today isn't logged yet; older run of 2
        when(foodLogRepository.findDistinctLoggedDatesDesc(userId, today))
                .thenReturn(List.of(d1, d2, d5, d6, today.minusDays(10), today.minusDays(11), today.minusDays(12)));
        when(weightLogRepository.findByUserIdAndDateGreaterThanEqualOrderByDateAsc(eq(userId), any()))
                .thenReturn(List.of(
                        UserWeightLog.builder().date(today.minusDays(6)).weightKg(new BigDecimal("74.00")).build(),
                        UserWeightLog.builder().date(today).weightKg(new BigDecimal("73.40")).build()
                ));
        when(targetHistoryService.resolveForDate(eq(userId), any())).thenReturn(target("2000.00"));

        AnalyticsResponse res = analyticsService.getSummary(userId, 7);

        assertEquals(7, res.days());
        assertEquals(7, res.daily().size());
        assertEquals(2, res.loggedDays());
        assertEquals(1, res.onTargetDays());
        assertEquals(new BigDecimal("50.0"), res.adherencePct());
        assertEquals(new BigDecimal("2225.0"), res.avgCaloriesKcal());
        assertEquals(new BigDecimal("140.0"), res.avgProteinG());
        assertEquals(new BigDecimal("2500.0"), res.avgWaterMl());
        assertEquals(2, res.currentStreakDays());
        assertEquals(3, res.longestStreakDays());
        assertEquals(new BigDecimal("-0.70"), res.weeklyWeightRateKg());
    }

    @Test
    void rejectsOutOfRangeDays() {
        UUID userId = UUID.randomUUID();
        assertThrows(InvalidRequestException.class, () -> analyticsService.getSummary(userId, 3));
        assertThrows(InvalidRequestException.class, () -> analyticsService.getSummary(userId, 120));
    }
}
