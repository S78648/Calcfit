package com.calorie.management.repository;

import com.calorie.management.entity.FoodItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FoodItemRepository extends JpaRepository<FoodItem, UUID> {

    @Query("""
            SELECT f FROM FoodItem f
            JOIN FETCH f.nutritionProfile np
            JOIN FETCH np.macros
            WHERE f.deletedAt IS NULL
            ORDER BY LOWER(f.name) ASC
            """)
    List<FoodItem> findActiveWithNutrition(Pageable pageable);

    @Query("""
            SELECT f FROM FoodItem f
            JOIN FETCH f.nutritionProfile np
            JOIN FETCH np.macros
            WHERE f.deletedAt IS NULL
              AND LOWER(f.name) LIKE LOWER(:pattern) ESCAPE '\\'
            ORDER BY LOWER(f.name) ASC
            """)
    List<FoodItem> searchActiveByName(@Param("pattern") String pattern, Pageable pageable);

    @Query("""
            SELECT f FROM FoodItem f
            JOIN FETCH f.nutritionProfile np
            JOIN FETCH np.macros
            WHERE f.id = :id
              AND f.deletedAt IS NULL
            """)
    Optional<FoodItem> findActiveByIdWithNutrition(@Param("id") UUID id);
}
