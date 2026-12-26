package com.calorie.management.entity;
import com.calorie.management.enums.MealTypeEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;


@Entity
@Table(name = "daily_food_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyFoodLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "meal_type", nullable = false)
    private MealTypeEnum mealType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_daily_logs_user")
    )
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "food_item_id",
            foreignKey = @ForeignKey(name = "fk_daily_logs_food")
    )
    private FoodItem foodItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "recipe_id",
            foreignKey = @ForeignKey(name = "fk_daily_logs_recipe")
    )
    private Recipe recipe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "nutrition_profile_id",
            foreignKey = @ForeignKey(name = "fk_daily_logs_nutrition")
    )
    private NutritionProfile nutritionProfile;

    @Column(name = "is_quick_add", nullable = false)
    @Builder.Default
    private Boolean isQuickAdd = false;

    @Column(name = "custom_name")
    private String customName;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    // Snapshot columns
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal calories;

    @Column(name = "protein_g", nullable = false, precision = 10, scale = 2)
    private BigDecimal proteinG;

    @Column(name = "carbs_g", nullable = false, precision = 10, scale = 2)
    private BigDecimal carbsG;

    @Column(name = "fat_g", nullable = false, precision = 10, scale = 2)
    private BigDecimal fatG;

    @Column(name = "fiber_g", nullable = false, precision = 10, scale = 2)
    private BigDecimal fiberG;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "nutrition_snapshot", columnDefinition = "jsonb", nullable = false)
    private String nutritionSnapshot;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}

