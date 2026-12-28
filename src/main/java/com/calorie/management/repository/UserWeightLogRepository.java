package com.calorie.management.repository;

import com.calorie.management.entity.UserWeightLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserWeightLogRepository extends JpaRepository<UserWeightLog, Long> {

    List<UserWeightLog> findByUserIdAndDateGreaterThanEqualOrderByDateAsc(UUID userId, LocalDate fromDate);

    Optional<UserWeightLog> findByUserIdAndDate(UUID userId, LocalDate date);

    Optional<UserWeightLog> findFirstByUserIdOrderByDateDesc(UUID userId);

    Optional<UserWeightLog> findByIdAndUserId(Long id, UUID userId);

    List<UserWeightLog> findByUserIdOrderByDateAsc(UUID userId);
}
