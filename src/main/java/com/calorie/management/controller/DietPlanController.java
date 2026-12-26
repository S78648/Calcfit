package com.calorie.management.controller;

import com.calorie.management.auth.service.CustomUserDetails;
import com.calorie.management.dto.DietPlanResponse;
import com.calorie.management.dto.MealSwapOptionResponse;
import com.calorie.management.dto.SwapDietPlanMealRequest;
import com.calorie.management.service.DietPlanService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Diet Plans")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/diet-plans")
@RequiredArgsConstructor
public class DietPlanController {

    private final DietPlanService dietPlanService;

    @GetMapping
    public ResponseEntity<DietPlanResponse> getOrGenerate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return ResponseEntity.ok(dietPlanService.getOrGenerate(principal.getUser().getId(), targetDate));
    }

    @PostMapping("/regenerate")
    public ResponseEntity<DietPlanResponse> regenerate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return ResponseEntity.ok(dietPlanService.regenerate(principal.getUser().getId(), targetDate));
    }

    @GetMapping("/meals/{mealId}/swaps")
    public ResponseEntity<List<MealSwapOptionResponse>> getSwaps(
            @PathVariable UUID mealId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(dietPlanService.getSwaps(principal.getUser().getId(), mealId));
    }

    @PutMapping("/meals/{mealId}")
    public ResponseEntity<DietPlanResponse> swapMeal(
            @PathVariable UUID mealId,
            @Valid @RequestBody SwapDietPlanMealRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(dietPlanService.swapMeal(principal.getUser().getId(), mealId, request));
    }
}
