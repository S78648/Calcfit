package com.calorie.management;

import com.calorie.management.dto.WeightLogListResponse;
import com.calorie.management.dto.WeightLogRequest;
import com.calorie.management.dto.WeightLogResponse;
import com.calorie.management.entity.User;
import com.calorie.management.entity.UserProfile;
import com.calorie.management.entity.UserTarget;
import com.calorie.management.entity.UserWeightLog;
import com.calorie.management.enums.ActivityLevel;
import com.calorie.management.enums.Gender;
import com.calorie.management.enums.GoalType;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.UserProfileRepository;
import com.calorie.management.repository.UserRepository;
import com.calorie.management.repository.UserTargetRepository;
import com.calorie.management.repository.UserWeightLogRepository;
import com.calorie.management.service.TargetCalculationService;
import com.calorie.management.service.TargetHistoryService;
import com.calorie.management.service.WeightLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
class WeightLogServiceTest {

    @Mock private UserWeightLogRepository weightLogRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserTargetRepository userTargetRepository;
    @Mock private TargetCalculationService targetCalculationService;
    @Mock private TargetHistoryService targetHistoryService;

    @InjectMocks
    private WeightLogService weightLogService;

    @Test
    void listComputesTotalChangeAndBoundsDays() {
        UUID userId = UUID.randomUUID();
        LocalDate d1 = LocalDate.now().minusDays(10);
        LocalDate d2 = LocalDate.now();
        when(weightLogRepository.findByUserIdAndDateGreaterThanEqualOrderByDateAsc(eq(userId), any()))
                .thenReturn(List.of(
                        UserWeightLog.builder().id(1L).date(d1).weightKg(new BigDecimal("75.00")).build(),
                        UserWeightLog.builder().id(2L).date(d2).weightKg(new BigDecimal("73.50")).build()
                ));
        when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.of(
                UserProfile.builder().weightKg(new BigDecimal("73.50")).targetWeightKg(new BigDecimal("70.00")).build()
        ));

        WeightLogListResponse res = weightLogService.list(userId, 30);

        assertEquals(new BigDecimal("75.00"), res.startWeightKg());
        assertEquals(new BigDecimal("73.50"), res.currentWeightKg());
        assertEquals(new BigDecimal("-1.50"), res.totalChangeKg());
        assertEquals(new BigDecimal("70.00"), res.targetWeightKg());
        assertThrows(InvalidRequestException.class, () -> weightLogService.list(userId, 3));
        assertThrows(InvalidRequestException.class, () -> weightLogService.list(userId, 400));
    }

    @Test
    void upsertRejectsFarFutureDate() {
        assertThrows(InvalidRequestException.class, () ->
                weightLogService.upsert(UUID.randomUUID(),
                        new WeightLogRequest(LocalDate.now().plusDays(4), new BigDecimal("72.0"), null)));
        verifyNoInteractions(weightLogRepository);
    }

    @Test
    void upsertLatestCheckInSyncsProfileAndSnapshotsTargetHistory() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        User user = User.builder().id(userId).build();
        UserProfile profile = UserProfile.builder()
                .userId(userId).user(user).fullName("Test User").age(28).gender(Gender.MALE)
                .heightCm(new BigDecimal("175")).weightKg(new BigDecimal("75.00"))
                .activityLevel(ActivityLevel.MODERATE).goalType(GoalType.WEIGHT_LOSS)
                .build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(weightLogRepository.findFirstByUserIdOrderByDateDesc(userId)).thenReturn(Optional.empty());
        when(weightLogRepository.findByUserIdAndDate(userId, today)).thenReturn(Optional.empty());
        when(weightLogRepository.save(any(UserWeightLog.class))).thenAnswer(inv -> {
            UserWeightLog w = inv.getArgument(0);
            w.setId(10L);
            return w;
        });
        when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userTargetRepository.findById(userId)).thenReturn(Optional.empty());
        when(userTargetRepository.save(any(UserTarget.class))).thenAnswer(inv -> inv.getArgument(0));

        WeightLogResponse res = weightLogService.upsert(userId, new WeightLogRequest(today, new BigDecimal("74.2"), "  Morning  "));

        assertEquals(10L, res.id());
        assertEquals(new BigDecimal("74.20"), res.weightKg());
        assertEquals("Morning", res.note());
        assertEquals(new BigDecimal("74.20"), profile.getWeightKg());
        verify(targetCalculationService).calculate(eq(profile), any(UserTarget.class));
        verify(targetHistoryService).snapshot(eq(user), any(UserTarget.class), eq(today));
    }

    @Test
    void upsertBackdatedEntryDoesNotOverwriteNewerProfileWeight() {
        UUID userId = UUID.randomUUID();
        LocalDate oldDate = LocalDate.now().minusDays(5);
        User user = User.builder().id(userId).build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(weightLogRepository.findFirstByUserIdOrderByDateDesc(userId))
                .thenReturn(Optional.of(UserWeightLog.builder().date(LocalDate.now()).build()));
        when(weightLogRepository.findByUserIdAndDate(userId, oldDate)).thenReturn(Optional.empty());
        when(weightLogRepository.save(any(UserWeightLog.class))).thenAnswer(inv -> inv.getArgument(0));

        weightLogService.upsert(userId, new WeightLogRequest(oldDate, new BigDecimal("76.0"), null));

        verifyNoInteractions(userProfileRepository, targetCalculationService, targetHistoryService);
    }

    @Test
    void deleteByOtherUserThrowsNotFound() {
        UUID attackerId = UUID.randomUUID();
        when(weightLogRepository.findByIdAndUserId(99L, attackerId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> weightLogService.delete(attackerId, 99L));
        verify(weightLogRepository, never()).delete(any());
    }
}
