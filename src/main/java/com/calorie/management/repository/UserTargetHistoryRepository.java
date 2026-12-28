package com.calorie.management.repository;

import com.calorie.management.entity.UserTargetHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface UserTargetHistoryRepository extends JpaRepository<UserTargetHistory, Long> {

    Optional<UserTargetHistory> findByUserIdAndEffectiveDate(UUID userId, LocalDate effectiveDate);

    Optional<UserTargetHistory> findFirstByUserIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
            UUID userId, LocalDate date
    );

    java.util.List<UserTargetHistory> findByUserIdOrderByEffectiveDateAsc(UUID userId);
}
