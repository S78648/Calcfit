package com.calorie.management.repository;

import com.calorie.management.entity.DailyFoodLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyFoodLogRepository extends JpaRepository<DailyFoodLog, Long> {

    @Query("""
            SELECT l FROM DailyFoodLog l
            LEFT JOIN FETCH l.foodItem
            JOIN FETCH l.nutritionProfile
            WHERE l.user.id = :userId
              AND l.date = :date
            ORDER BY l.createdAt ASC, l.id ASC
            """)
    List<DailyFoodLog> findByUserIdAndDateWithDetails(
            @Param("userId") UUID userId,
            @Param("date") LocalDate date
    );

    Optional<DailyFoodLog> findByIdAndUserId(Long id, UUID userId);
}
