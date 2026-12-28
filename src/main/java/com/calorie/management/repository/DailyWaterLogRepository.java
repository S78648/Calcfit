package com.calorie.management.repository;

import com.calorie.management.entity.DailyWaterLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyWaterLogRepository extends JpaRepository<DailyWaterLog, Long> {

    List<DailyWaterLog> findByUserIdAndDateOrderByCreatedAtAscIdAsc(UUID userId, LocalDate date);

    Optional<DailyWaterLog> findByIdAndUserId(Long id, UUID userId);

    List<DailyWaterLog> findByUserIdAndDateBetweenOrderByDateAsc(UUID userId, LocalDate fromDate, LocalDate toDate);

    List<DailyWaterLog> findByUserIdOrderByDateAscIdAsc(UUID userId);
}
