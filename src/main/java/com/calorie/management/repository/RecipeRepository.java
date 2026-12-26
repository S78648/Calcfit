package com.calorie.management.repository;

import com.calorie.management.entity.Recipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecipeRepository extends JpaRepository<Recipe, UUID> {

    @Query("""
            SELECT r FROM Recipe r
            LEFT JOIN FETCH r.nutritionProfile np
            LEFT JOIN FETCH np.macros
            WHERE r.user.id = :userId
              AND r.deletedAt IS NULL
            ORDER BY r.createdAt DESC
            """)
    List<Recipe> findActiveByUserWithNutrition(@Param("userId") UUID userId);

    @Query("""
            SELECT r FROM Recipe r
            LEFT JOIN FETCH r.nutritionProfile np
            LEFT JOIN FETCH np.macros
            WHERE r.id = :id
              AND r.user.id = :userId
              AND r.deletedAt IS NULL
            """)
    Optional<Recipe> findActiveByIdAndUserWithNutrition(@Param("id") UUID id, @Param("userId") UUID userId);
}
