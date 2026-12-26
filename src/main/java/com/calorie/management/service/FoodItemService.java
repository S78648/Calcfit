package com.calorie.management.service;

import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.FoodItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FoodItemService {

    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 50;

    private final FoodItemRepository foodItemRepository;

    @Transactional(readOnly = true)
    public List<FoodItemResponse> search(String query, Integer limit) {
        int resolvedLimit = limit == null ? DEFAULT_LIMIT : limit;
        if (resolvedLimit < 1 || resolvedLimit > MAX_LIMIT) {
            throw new InvalidRequestException("limit: must be between 1 and " + MAX_LIMIT);
        }

        PageRequest page = PageRequest.of(0, resolvedLimit);
        String trimmed = query == null ? "" : query.trim();

        List<FoodItem> items = trimmed.isEmpty()
                ? foodItemRepository.findActiveWithNutrition(page)
                : foodItemRepository.searchActiveByName("%" + escapeLike(trimmed) + "%", page);

        return items.stream()
                .map(FoodItemService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FoodItemResponse getById(UUID id) {
        FoodItem item = foodItemRepository.findActiveByIdWithNutrition(id)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));
        return toResponse(item);
    }

    static String escapeLike(String raw) {
        return raw
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    public static FoodItemResponse toResponse(FoodItem item) {
        NutritionProfile profile = item.getNutritionProfile();
        NutritionMacros macros = profile.getMacros();
        return new FoodItemResponse(
                item.getId(),
                item.getName(),
                item.getServingSize(),
                profile.getReferenceQuantity(),
                profile.getReferenceUnit(),
                macros.getCaloriesKcal(),
                macros.getProteinG(),
                macros.getCarbsG(),
                macros.getFatG(),
                macros.getFiberG()
        );
    }
}
