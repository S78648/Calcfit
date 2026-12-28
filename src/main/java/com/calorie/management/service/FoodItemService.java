package com.calorie.management.service;

import com.calorie.management.dto.CreateFoodItemRequest;
import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.entity.User;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.repository.NutritionProfileRepository;
import com.calorie.management.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FoodItemService {

    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 50;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal ONE = BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);

    private final FoodItemRepository foodItemRepository;
    private final NutritionProfileRepository nutritionProfileRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<FoodItemResponse> search(UUID userId, String query, Integer limit, boolean customOnly) {
        int resolvedLimit = limit == null ? DEFAULT_LIMIT : limit;
        if (resolvedLimit < 1 || resolvedLimit > MAX_LIMIT) {
            throw new InvalidRequestException("limit: must be between 1 and " + MAX_LIMIT);
        }

        PageRequest page = PageRequest.of(0, resolvedLimit);
        String trimmed = query == null ? "" : query.trim();

        List<FoodItem> items;
        if (customOnly) {
            items = trimmed.isEmpty()
                    ? foodItemRepository.findCustomByUserWithNutrition(userId, page)
                    : foodItemRepository.searchCustomByUserByName(userId, "%" + escapeLike(trimmed) + "%", page);
        } else {
            items = trimmed.isEmpty()
                    ? foodItemRepository.findVisibleWithNutrition(userId, page)
                    : foodItemRepository.searchVisibleByName(userId, "%" + escapeLike(trimmed) + "%", page);
        }

        return items.stream()
                .map(FoodItemService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FoodItemResponse getById(UUID userId, UUID id) {
        FoodItem item = foodItemRepository.findVisibleByIdWithNutrition(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Food item not found"));
        return toResponse(item);
    }

    @Transactional
    public FoodItemResponse createCustom(UUID userId, CreateFoodItemRequest request) {
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String name = request.name().trim();
        BigDecimal refQty = scale(request.referenceQuantity() != null ? request.referenceQuantity() : ONE);
        String refUnit = request.referenceUnit() != null && !request.referenceUnit().isBlank()
                ? request.referenceUnit().trim()
                : "serving";

        NutritionProfile profile = NutritionProfile.builder()
                .referenceQuantity(refQty)
                .referenceUnit(refUnit)
                .build();

        NutritionMacros macros = NutritionMacros.builder()
                .nutritionProfile(profile)
                .caloriesKcal(scale(request.caloriesKcal()))
                .proteinG(scale(request.proteinG() != null ? request.proteinG() : ZERO))
                .carbsG(scale(request.carbsG() != null ? request.carbsG() : ZERO))
                .fatG(scale(request.fatG() != null ? request.fatG() : ZERO))
                .fiberG(scale(request.fiberG() != null ? request.fiberG() : ZERO))
                .build();
        profile.setMacros(macros);

        NutritionProfile savedProfile = nutritionProfileRepository.save(profile);

        FoodItem item = FoodItem.builder()
                .name(name)
                .servingSize(refQty)
                .nutritionProfile(savedProfile)
                .createdBy(owner)
                .build();

        return toResponse(foodItemRepository.save(item));
    }

    @Transactional
    public void deleteCustom(UUID userId, UUID id) {
        FoodItem item = foodItemRepository.findOwnedCustomById(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Custom food item not found"));
        item.setDeletedAt(LocalDateTime.now());
        foodItemRepository.save(item);
    }

    static String escapeLike(String raw) {
        return raw
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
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
                macros.getFiberG(),
                item.getCreatedBy() != null
        );
    }
}
