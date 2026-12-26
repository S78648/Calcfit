package com.calorie.management.controller;

import com.calorie.management.auth.service.CustomUserDetails;
import com.calorie.management.dto.CreateRecipeRequest;
import com.calorie.management.dto.FoodLogResponse;
import com.calorie.management.dto.LogRecipeRequest;
import com.calorie.management.dto.RecipeResponse;
import com.calorie.management.service.RecipeService;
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

@Tag(name = "Recipes")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/recipes")
@RequiredArgsConstructor
public class RecipeController {

    private final RecipeService recipeService;

    @GetMapping
    public ResponseEntity<List<RecipeResponse>> list(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(recipeService.list(principal.getUser().getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RecipeResponse> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(recipeService.getById(principal.getUser().getId(), id));
    }

    @PostMapping
    public ResponseEntity<RecipeResponse> create(
            @Valid @RequestBody CreateRecipeRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(recipeService.create(principal.getUser().getId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        recipeService.delete(principal.getUser().getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/log")
    public ResponseEntity<FoodLogResponse> logRecipe(
            @PathVariable UUID id,
            @Valid @RequestBody LogRecipeRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(recipeService.logRecipe(principal.getUser().getId(), id, request));
    }
}
