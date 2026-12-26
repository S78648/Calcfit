package com.calorie.management.controller;

import com.calorie.management.auth.service.CustomUserDetails;
import com.calorie.management.dto.CreateFoodLogRequest;
import com.calorie.management.dto.DailyFoodLogListResponse;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.service.FoodLogService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Tag(name = "Daily Food Logs")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/food-logs")
@RequiredArgsConstructor
public class FoodLogController {

    private final FoodLogService foodLogService;

    @GetMapping
    public ResponseEntity<DailyFoodLogListResponse> getByDate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return ResponseEntity.ok(foodLogService.getByDate(principal.getUser().getId(), targetDate));
    }

    @PostMapping
    public ResponseEntity<FoodLogResponse> create(
            @Valid @RequestBody CreateFoodLogRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        FoodLogResponse created = foodLogService.create(principal.getUser().getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        foodLogService.delete(principal.getUser().getId(), id);
        return ResponseEntity.noContent().build();
    }
}
