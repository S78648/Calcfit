package com.calorie.management.repository;

import com.calorie.management.entity.RecipeFoodItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RecipeFoodItemRepository extends JpaRepository<RecipeFoodItem, Long> {

    @Query("""
            SELECT rfi FROM RecipeFoodItem rfi
            JOIN FETCH rfi.foodItem f
            JOIN FETCH f.nutritionProfile np
            JOIN FETCH np.macros
            WHERE rfi.recipe.id = :recipeId
            ORDER BY rfi.id ASC
            """)
    List<RecipeFoodItem> findByRecipeIdWithFood(@Param("recipeId") UUID recipeId);
}
