package com.calorie.management.controller;

import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.service.FoodItemService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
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
            @RequestParam(required = false) Integer limit
    ) {
        return ResponseEntity.ok(foodItemService.search(query, limit));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FoodItemResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(foodItemService.getById(id));
    }
}
