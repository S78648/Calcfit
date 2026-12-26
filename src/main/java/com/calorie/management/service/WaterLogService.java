package com.calorie.management.service;

import com.calorie.management.dto.DailyWaterLogListResponse;
import com.calorie.management.dto.WaterLogRequest;
import com.calorie.management.dto.WaterLogResponse;
import com.calorie.management.entity.DailyWaterLog;
import com.calorie.management.entity.User;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.DailyWaterLogRepository;
import com.calorie.management.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WaterLogService {

    private final DailyWaterLogRepository waterLogRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public DailyWaterLogListResponse getByDate(UUID userId, LocalDate date) {
        List<DailyWaterLog> rows = waterLogRepository.findByUserIdAndDateOrderByCreatedAtAscIdAsc(userId, date);
        int totalMl = rows.stream().mapToInt(DailyWaterLog::getAmountMl).sum();
        List<WaterLogResponse> entries = rows.stream()
                .map(r -> new WaterLogResponse(r.getId(), r.getDate(), r.getAmountMl(), r.getCreatedAt()))
                .toList();
        return new DailyWaterLogListResponse(date, totalMl, entries);
    }

    @Transactional
    public WaterLogResponse create(UUID userId, WaterLogRequest request) {
        if (request.date().isAfter(LocalDate.now().plusDays(1))) {
            throw new InvalidRequestException("date: cannot log water for a future date");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        DailyWaterLog saved = waterLogRepository.save(DailyWaterLog.builder()
                .user(user)
                .date(request.date())
                .amountMl(request.amountMl())
                .build());
        return new WaterLogResponse(saved.getId(), saved.getDate(), saved.getAmountMl(), saved.getCreatedAt());
    }

    @Transactional
    public void delete(UUID userId, Long logId) {
        DailyWaterLog row = waterLogRepository.findByIdAndUserId(logId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Water log entry not found"));
        waterLogRepository.delete(row);
    }
}
