package com.calorie.management.service;

import com.calorie.management.dto.AnalyticsResponse;
import com.calorie.management.dto.AnalyticsResponse.DailyPoint;
import com.calorie.management.dto.UserTargetResponse;
import com.calorie.management.entity.DailyFoodLog;
import com.calorie.management.entity.DailyWaterLog;
import com.calorie.management.entity.UserWeightLog;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.repository.DailyFoodLogRepository;
import com.calorie.management.repository.DailyWaterLogRepository;
import com.calorie.management.repository.UserWeightLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    public static final int DEFAULT_DAYS = 7;
    public static final int MIN_DAYS = 7;
    public static final int MAX_DAYS = 90;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ADHERENCE_TOLERANCE = new BigDecimal("0.10");

    private final DailyFoodLogRepository foodLogRepository;
    private final DailyWaterLogRepository waterLogRepository;
    private final UserWeightLogRepository weightLogRepository;
    private final TargetHistoryService targetHistoryService;

    @Transactional(readOnly = true)
    public AnalyticsResponse getSummary(UUID userId, Integer days) {
        int windowDays = days == null ? DEFAULT_DAYS : days;
        if (windowDays < MIN_DAYS || windowDays > MAX_DAYS) {
            throw new InvalidRequestException("days: must be between " + MIN_DAYS + " and " + MAX_DAYS);
        }

        LocalDate today = LocalDate.now();
        LocalDate fromDate = today.minusDays(windowDays - 1L);

        List<DailyFoodLog> foodLogs = foodLogRepository.findByUserIdAndDateBetweenOrderByDateAsc(userId, fromDate, today);
        List<DailyWaterLog> waterLogs = waterLogRepository.findByUserIdAndDateBetweenOrderByDateAsc(userId, fromDate, today);
        List<LocalDate> distinctDatesDesc = foodLogRepository.findDistinctLoggedDatesDesc(userId, today);
        List<UserWeightLog> weightLogs = weightLogRepository.findByUserIdAndDateGreaterThanEqualOrderByDateAsc(userId, fromDate);

        Map<LocalDate, BigDecimal[]> foodByDate = new HashMap<>();
        for (DailyFoodLog log : foodLogs) {
            BigDecimal[] sums = foodByDate.computeIfAbsent(log.getDate(), d -> new BigDecimal[]{ZERO, ZERO, ZERO, ZERO, ZERO});
            sums[0] = sums[0].add(log.getCalories());
            sums[1] = sums[1].add(log.getProteinG());
            sums[2] = sums[2].add(log.getCarbsG());
            sums[3] = sums[3].add(log.getFatG());
            sums[4] = sums[4].add(log.getFiberG());
        }

        Map<LocalDate, BigDecimal> waterByDate = new HashMap<>();
        for (DailyWaterLog log : waterLogs) {
            waterByDate.merge(log.getDate(), BigDecimal.valueOf(log.getAmountMl()), BigDecimal::add);
        }

        UserTargetResponse currentTarget = targetHistoryService.resolveForDate(userId, today);

        List<DailyPoint> daily = new ArrayList<>(windowDays);
        int loggedDays = 0;
        int onTargetDays = 0;
        BigDecimal totalKcal = ZERO;
        BigDecimal totalP = ZERO;
        BigDecimal totalC = ZERO;
        BigDecimal totalF = ZERO;
        BigDecimal totalFib = ZERO;
        BigDecimal totalWater = ZERO;
        int waterDays = 0;

        for (LocalDate d = fromDate; !d.isAfter(today); d = d.plusDays(1)) {
            BigDecimal[] sums = foodByDate.get(d);
            boolean logged = sums != null;
            BigDecimal kcal = logged ? scale(sums[0]) : ZERO;
            BigDecimal p = logged ? scale(sums[1]) : ZERO;
            BigDecimal c = logged ? scale(sums[2]) : ZERO;
            BigDecimal f = logged ? scale(sums[3]) : ZERO;
            BigDecimal fib = logged ? scale(sums[4]) : ZERO;
            BigDecimal waterMl = scale(waterByDate.getOrDefault(d, ZERO));

            UserTargetResponse dayTarget = targetHistoryService.resolveForDate(userId, d);
            BigDecimal targetKcal = dayTarget != null ? scale(dayTarget.caloriesKcal()) : ZERO;
            boolean onTarget = logged && isOnTarget(kcal, targetKcal);

            if (logged) {
                loggedDays++;
                if (onTarget) onTargetDays++;
                totalKcal = totalKcal.add(kcal);
                totalP = totalP.add(p);
                totalC = totalC.add(c);
                totalF = totalF.add(f);
                totalFib = totalFib.add(fib);
            }
            if (waterMl.compareTo(BigDecimal.ZERO) > 0) {
                waterDays++;
                totalWater = totalWater.add(waterMl);
            }

            daily.add(new DailyPoint(d, kcal, targetKcal, p, c, f, waterMl, logged, onTarget));
        }

        int currentStreak = computeCurrentStreak(distinctDatesDesc, today);
        int longestStreak = computeLongestStreak(distinctDatesDesc);
        BigDecimal adherencePct = loggedDays > 0
                ? BigDecimal.valueOf(onTargetDays).multiply(HUNDRED).divide(BigDecimal.valueOf(loggedDays), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        BigDecimal weeklyWeightRate = computeWeeklyWeightRate(weightLogs);

        return new AnalyticsResponse(
                windowDays,
                fromDate,
                today,
                loggedDays,
                currentStreak,
                longestStreak,
                onTargetDays,
                adherencePct,
                avg(totalKcal, loggedDays),
                avg(totalP, loggedDays),
                avg(totalC, loggedDays),
                avg(totalF, loggedDays),
                avg(totalFib, loggedDays),
                avg(totalWater, waterDays),
                currentTarget != null ? scale(currentTarget.caloriesKcal()) : ZERO,
                currentTarget != null ? scale(currentTarget.proteinGrams()) : ZERO,
                currentTarget != null ? scale(currentTarget.carbsGrams()) : ZERO,
                currentTarget != null ? scale(currentTarget.fatGrams()) : ZERO,
                currentTarget != null ? scale(currentTarget.fiberGrams()) : ZERO,
                currentTarget != null ? scale(currentTarget.waterMl()) : ZERO,
                weeklyWeightRate,
                daily
        );
    }

    static boolean isOnTarget(BigDecimal intake, BigDecimal target) {
        if (target == null || target.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        BigDecimal diff = intake.subtract(target).abs();
        BigDecimal maxDiff = target.multiply(ADHERENCE_TOLERANCE);
        return diff.compareTo(maxDiff) <= 0;
    }

    /** Preserves streak if the user hasn't logged yet today but logged yesterday. */
    static int computeCurrentStreak(List<LocalDate> distinctDatesDesc, LocalDate today) {
        if (distinctDatesDesc.isEmpty()) return 0;
        LocalDate first = distinctDatesDesc.get(0);
        if (!first.equals(today) && !first.equals(today.minusDays(1))) {
            return 0;
        }
        int streak = 1;
        LocalDate expected = first.minusDays(1);
        for (int i = 1; i < distinctDatesDesc.size(); i++) {
            LocalDate d = distinctDatesDesc.get(i);
            if (d.equals(expected)) {
                streak++;
                expected = expected.minusDays(1);
            } else if (d.isBefore(expected)) {
                break;
            }
        }
        return streak;
    }

    static int computeLongestStreak(List<LocalDate> distinctDatesDesc) {
        if (distinctDatesDesc.isEmpty()) return 0;
        int longest = 1;
        int run = 1;
        for (int i = 1; i < distinctDatesDesc.size(); i++) {
            long gap = ChronoUnit.DAYS.between(distinctDatesDesc.get(i), distinctDatesDesc.get(i - 1));
            if (gap == 1) {
                run++;
                if (run > longest) longest = run;
            } else if (gap > 1) {
                run = 1;
            }
        }
        return longest;
    }

    static BigDecimal computeWeeklyWeightRate(List<UserWeightLog> sortedAsc) {
        if (sortedAsc.size() < 2) return null;
        UserWeightLog first = sortedAsc.get(0);
        UserWeightLog last = sortedAsc.get(sortedAsc.size() - 1);
        long daysBetween = ChronoUnit.DAYS.between(first.getDate(), last.getDate());
        if (daysBetween < 1) return null;
        BigDecimal delta = last.getWeightKg().subtract(first.getWeightKg());
        return delta.multiply(BigDecimal.valueOf(7))
                .divide(BigDecimal.valueOf(daysBetween), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal avg(BigDecimal total, int count) {
        if (count <= 0) return ZERO;
        return total.divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
