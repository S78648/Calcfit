package com.calorie.management.repository;

import com.calorie.management.entity.DietPlanMeal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DietPlanMealRepository extends JpaRepository<DietPlanMeal, UUID> {

    @Query("""
            SELECT m FROM DietPlanMeal m
            LEFT JOIN FETCH m.foodItem f
            LEFT JOIN FETCH f.nutritionProfile np
            LEFT JOIN FETCH np.macros
            WHERE m.dietPlan.id = :dietPlanId
            """)
    List<DietPlanMeal> findByDietPlanIdWithFood(@Param("dietPlanId") UUID dietPlanId);

    @Query("""
            SELECT m FROM DietPlanMeal m
            JOIN FETCH m.dietPlan dp
            LEFT JOIN FETCH m.foodItem f
            LEFT JOIN FETCH f.nutritionProfile np
            LEFT JOIN FETCH np.macros
            WHERE m.id = :mealId
              AND dp.user.id = :userId
            """)
    Optional<DietPlanMeal> findByIdAndUserIdWithFood(@Param("mealId") UUID mealId, @Param("userId") UUID userId);
}
