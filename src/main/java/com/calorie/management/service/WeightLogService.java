package com.calorie.management.service;

import com.calorie.management.dto.WeightLogListResponse;
import com.calorie.management.dto.WeightLogRequest;
import com.calorie.management.dto.WeightLogResponse;
import com.calorie.management.entity.User;
import com.calorie.management.entity.UserProfile;
import com.calorie.management.entity.UserTarget;
import com.calorie.management.entity.UserWeightLog;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.UserProfileRepository;
import com.calorie.management.repository.UserRepository;
import com.calorie.management.repository.UserTargetRepository;
import com.calorie.management.repository.UserWeightLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WeightLogService {

    public static final int DEFAULT_DAYS = 90;
    public static final int MIN_DAYS = 7;
    public static final int MAX_DAYS = 365;

    private final UserWeightLogRepository weightLogRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserTargetRepository userTargetRepository;
    private final TargetCalculationService targetCalculationService;
    private final TargetHistoryService targetHistoryService;

    @Transactional(readOnly = true)
    public WeightLogListResponse list(UUID userId, Integer days) {
        int windowDays = days == null ? DEFAULT_DAYS : days;
        if (windowDays < MIN_DAYS || windowDays > MAX_DAYS) {
            throw new InvalidRequestException("days: must be between " + MIN_DAYS + " and " + MAX_DAYS);
        }

        LocalDate fromDate = LocalDate.now().minusDays(windowDays - 1L);
        List<UserWeightLog> rows = weightLogRepository.findByUserIdAndDateGreaterThanEqualOrderByDateAsc(userId, fromDate);
        UserProfile profile = userProfileRepository.findByUserId(userId).orElse(null);

        BigDecimal profileWeight = profile != null ? scale(profile.getWeightKg()) : null;
        BigDecimal targetWeight = profile != null && profile.getTargetWeightKg() != null
                ? scale(profile.getTargetWeightKg())
                : null;

        BigDecimal startWeight = !rows.isEmpty() ? scale(rows.get(0).getWeightKg()) : profileWeight;
        BigDecimal currentWeight = !rows.isEmpty() ? scale(rows.get(rows.size() - 1).getWeightKg()) : profileWeight;
        BigDecimal change = (startWeight != null && currentWeight != null)
                ? scale(currentWeight.subtract(startWeight))
                : null;

        List<WeightLogResponse> entries = rows.stream()
                .map(WeightLogService::toResponse)
                .toList();

        return new WeightLogListResponse(currentWeight, startWeight, targetWeight, change, entries);
    }

    @Transactional
    public WeightLogResponse upsert(UUID userId, WeightLogRequest request) {
        FoodLogService.rejectFarFutureDate(request.date());

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String cleanNote = request.note() == null || request.note().trim().isEmpty()
                ? null
                : request.note().trim();
        BigDecimal weight = scale(request.weightKg());

        // Check if this entry is at least as recent as the user's latest logged weight.
        boolean isLatest = weightLogRepository.findFirstByUserIdOrderByDateDesc(userId)
                .map(latest -> !request.date().isBefore(latest.getDate()))
                .orElse(true);

        UserWeightLog entry = weightLogRepository
                .findByUserIdAndDate(userId, request.date())
                .orElseGet(() -> UserWeightLog.builder()
                        .user(user)
                        .date(request.date())
                        .build());

        entry.setWeightKg(weight);
        entry.setNote(cleanNote);
        UserWeightLog saved = weightLogRepository.save(entry);

        // Keep profile weight and daily targets synced when logging the latest check-in.
        if (isLatest) {
            userProfileRepository.findByUserId(userId).ifPresent(profile -> {
                profile.setWeightKg(weight);
                UserProfile savedProfile = userProfileRepository.save(profile);
                if (isProfileComplete(savedProfile)) {
                    UserTarget target = userTargetRepository.findById(userId)
                            .orElseGet(() -> {
                                UserTarget t = new UserTarget();
                                t.setUserId(userId);
                                return t;
                            });
                    targetCalculationService.calculate(savedProfile, target);
                    UserTarget savedTarget = userTargetRepository.save(target);
                    targetHistoryService.snapshot(user, savedTarget, LocalDate.now());
                }
            });
        }

        return toResponse(saved);
    }

    @Transactional
    public void delete(UUID userId, Long id) {
        UserWeightLog entry = weightLogRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Weight log entry not found"));
        weightLogRepository.delete(entry);
    }

    private static boolean isProfileComplete(UserProfile profile) {
        return profile.getAge() != null
                && profile.getGender() != null
                && profile.getHeightCm() != null
                && profile.getFullName() != null
                && profile.getWeightKg() != null
                && profile.getActivityLevel() != null
                && profile.getGoalType() != null;
    }

    private static WeightLogResponse toResponse(UserWeightLog row) {
        return new WeightLogResponse(row.getId(), row.getDate(), scale(row.getWeightKg()), row.getNote(), row.getUpdatedAt());
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }
}
