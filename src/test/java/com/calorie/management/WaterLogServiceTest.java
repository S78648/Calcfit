package com.calorie.management;

import com.calorie.management.dto.DailyWaterLogListResponse;
import com.calorie.management.dto.WaterLogRequest;
import com.calorie.management.dto.WaterLogResponse;
import com.calorie.management.entity.DailyWaterLog;
import com.calorie.management.entity.User;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyWaterLogRepository;
import com.calorie.management.repository.UserRepository;
import com.calorie.management.service.WaterLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WaterLogServiceTest {

    @Mock
    private DailyWaterLogRepository waterLogRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private WaterLogService waterLogService;

    @Test
    void getByDateSumsWaterLogs() {
        UUID userId = UUID.randomUUID();
        LocalDate date = LocalDate.now();
        when(waterLogRepository.findByUserIdAndDateOrderByCreatedAtAscIdAsc(userId, date))
                .thenReturn(List.of(
                        DailyWaterLog.builder().id(1L).date(date).amountMl(250).build(),
                        DailyWaterLog.builder().id(2L).date(date).amountMl(500).build()
                ));

        DailyWaterLogListResponse res = waterLogService.getByDate(userId, date);

        assertEquals(750, res.totalMl());
        assertEquals(2, res.entries().size());
    }

    @Test
    void createRejectsFarFutureDate() {
        assertThrows(InvalidRequestException.class, () ->
                waterLogService.create(UUID.randomUUID(), new WaterLogRequest(LocalDate.now().plusDays(3), 250)));
        verifyNoInteractions(waterLogRepository);
    }

    @Test
    void createPersistsWaterLog() {
        UUID userId = UUID.randomUUID();
        LocalDate date = LocalDate.now();
        when(userRepository.findById(userId)).thenReturn(Optional.of(User.builder().id(userId).build()));
        when(waterLogRepository.save(any(DailyWaterLog.class))).thenAnswer(inv -> {
            DailyWaterLog row = inv.getArgument(0);
            row.setId(7L);
            return row;
        });

        WaterLogResponse res = waterLogService.create(userId, new WaterLogRequest(date, 250));

        assertEquals(7L, res.id());
        assertEquals(250, res.amountMl());
    }

    @Test
    void deleteByOtherUserThrowsNotFound() {
        UUID attackerId = UUID.randomUUID();
        when(waterLogRepository.findByIdAndUserId(7L, attackerId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> waterLogService.delete(attackerId, 7L));
        verify(waterLogRepository, never()).delete(any());
    }
}
