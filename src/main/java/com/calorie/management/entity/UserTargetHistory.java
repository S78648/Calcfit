package com.calorie.management.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_target_history",
        uniqueConstraints = @UniqueConstraint(name = "uq_target_history_user_date", columnNames = {"user_id", "effective_date"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserTargetHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_target_history_user")
    )
    private User user;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "target_calories", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetCalories;

    @Column(name = "target_protein_grams", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetProteinGrams;

    @Column(name = "target_carbs_grams", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetCarbsGrams;

    @Column(name = "target_fat_grams", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetFatGrams;

    @Column(name = "target_fiber_grams", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetFiberGrams;

    @Column(name = "target_water_ml", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetWaterMl;

    @Column(name = "bmr", precision = 10, scale = 2)
    private BigDecimal bmr;

    @Column(name = "tdee", precision = 10, scale = 2)
    private BigDecimal tdee;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
