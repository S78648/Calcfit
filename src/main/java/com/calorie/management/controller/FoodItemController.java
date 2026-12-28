package com.calorie.management.controller;

import com.calorie.management.auth.service.CustomUserDetails;
import com.calorie.management.dto.CreateFoodItemRequest;
import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.service.FoodItemService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Food Catalog")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/food-items")
@RequiredArgsConstructor
public class FoodItemController {

    private final FoodItemService foodItemService;

    @GetMapping
    public ResponseEntity<List<FoodItemResponse>> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Integer limit,
            @RequestParam(defaultValue = "false") boolean customOnly,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(foodItemService.search(principal.getUser().getId(), query, limit, customOnly));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FoodItemResponse> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(foodItemService.getById(principal.getUser().getId(), id));
    }

    @PostMapping
    public ResponseEntity<FoodItemResponse> createCustom(
            @Valid @RequestBody CreateFoodItemRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        FoodItemResponse created = foodItemService.createCustom(principal.getUser().getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustom(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        foodItemService.deleteCustom(principal.getUser().getId(), id);
        return ResponseEntity.noContent().build();
    }
}
