package com.calorie.management.repository;

import com.calorie.management.entity.DailyFoodLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyFoodLogRepository extends JpaRepository<DailyFoodLog, Long> {

    // LEFT JOIN FETCH on nutritionProfile so quick-add logs (null nutrition_profile_id) are included.
    @Query("""
            SELECT l FROM DailyFoodLog l
            LEFT JOIN FETCH l.foodItem
            LEFT JOIN FETCH l.recipe
            LEFT JOIN FETCH l.nutritionProfile
            WHERE l.user.id = :userId
              AND l.date = :date
            ORDER BY l.createdAt ASC, l.id ASC
            """)
    List<DailyFoodLog> findByUserIdAndDateWithDetails(
            @Param("userId") UUID userId,
            @Param("date") LocalDate date
    );

    @Query("""
            SELECT l FROM DailyFoodLog l
            LEFT JOIN FETCH l.foodItem
            LEFT JOIN FETCH l.recipe
            LEFT JOIN FETCH l.nutritionProfile np
            LEFT JOIN FETCH np.macros
            WHERE l.id = :id
              AND l.user.id = :userId
            """)
    Optional<DailyFoodLog> findByIdAndUserIdWithDetails(@Param("id") Long id, @Param("userId") UUID userId);

    Optional<DailyFoodLog> findByIdAndUserId(Long id, UUID userId);

    @Query("""
            SELECT l FROM DailyFoodLog l
            JOIN FETCH l.foodItem f
            JOIN FETCH f.nutritionProfile np
            JOIN FETCH np.macros
            WHERE l.user.id = :userId
              AND l.isQuickAdd = false
              AND f.deletedAt IS NULL
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<DailyFoodLog> findRecentCatalogLogsByUser(@Param("userId") UUID userId, Pageable pageable);

    List<DailyFoodLog> findByUserIdAndDateBetweenOrderByDateAsc(UUID userId, LocalDate fromDate, LocalDate toDate);

    @Query("""
            SELECT DISTINCT l.date FROM DailyFoodLog l
            WHERE l.user.id = :userId
              AND l.date <= :today
            ORDER BY l.date DESC
            """)
    List<LocalDate> findDistinctLoggedDatesDesc(@Param("userId") UUID userId, @Param("today") LocalDate today);

    @Query("""
            SELECT l FROM DailyFoodLog l
            LEFT JOIN FETCH l.foodItem
            LEFT JOIN FETCH l.recipe
            WHERE l.user.id = :userId
            ORDER BY l.date ASC, l.id ASC
            """)
    List<DailyFoodLog> findAllByUserIdWithNames(@Param("userId") UUID userId);
}
