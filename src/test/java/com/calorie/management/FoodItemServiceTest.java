package com.calorie.management;

import com.calorie.management.dto.FoodItemResponse;
import com.calorie.management.entity.FoodItem;
import com.calorie.management.entity.NutritionMacros;
import com.calorie.management.entity.NutritionProfile;
import com.calorie.management.exception.InvalidRequestException;
import com.calorie.management.exception.ResourceNotFoundException;
import com.calorie.management.repository.FoodItemRepository;
import com.calorie.management.service.FoodItemService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FoodItemServiceTest {

    @Mock
    private FoodItemRepository foodItemRepository;

    @InjectMocks
    private FoodItemService foodItemService;

    private FoodItem sampleFood(String name) {
        NutritionMacros macros = NutritionMacros.builder()
                .caloriesKcal(new BigDecimal("210.00"))
                .proteinG(new BigDecimal("11.20"))
                .carbsG(new BigDecimal("26.50"))
                .fatG(new BigDecimal("6.40"))
                .fiberG(new BigDecimal("6.20"))
                .build();

        NutritionProfile profile = NutritionProfile.builder()
                .id(UUID.randomUUID())
                .referenceQuantity(new BigDecimal("200.00"))
                .referenceUnit("g")
                .macros(macros)
                .build();

        return FoodItem.builder()
                .id(UUID.randomUUID())
                .name(name)
                .servingSize(new BigDecimal("200.00"))
                .nutritionProfile(profile)
                .build();
    }

    @Test
    void blankQueryListsActiveItemsWithDefaultLimit() {
        when(foodItemRepository.findActiveWithNutrition(any(Pageable.class)))
                .thenReturn(List.of(sampleFood("Yellow Dal Tadka")));

        List<FoodItemResponse> results = foodItemService.search("   ", null);

        assertEquals(1, results.size());
        assertEquals("Yellow Dal Tadka", results.get(0).name());
        assertEquals(new BigDecimal("210.00"), results.get(0).caloriesKcal());
        verify(foodItemRepository).findActiveWithNutrition(PageRequest.of(0, FoodItemService.DEFAULT_LIMIT));
        verify(foodItemRepository, never()).searchActiveByName(any(), any());
    }

    @Test
    void searchEscapesSqlLikeWildcardsAndTrimsQuery() {
        when(foodItemRepository.searchActiveByName(any(), any(Pageable.class)))
                .thenReturn(List.of());

        foodItemService.search("  100%_pure\\dal  ", 10);

        ArgumentCaptor<String> patternCaptor = ArgumentCaptor.forClass(String.class);
        verify(foodItemRepository).searchActiveByName(patternCaptor.capture(), eq(PageRequest.of(0, 10)));
        assertEquals("%100\\%\\_pure\\\\dal%", patternCaptor.getValue());
    }

    @Test
    void limitOutOfBoundsThrowsInvalidRequest() {
        assertThrows(InvalidRequestException.class, () -> foodItemService.search("dal", 0));
        assertThrows(InvalidRequestException.class, () -> foodItemService.search("dal", -3));
        assertThrows(InvalidRequestException.class, () -> foodItemService.search("dal", 51));
        verifyNoInteractions(foodItemRepository);
    }

    @Test
    void missingOrDeletedFoodThrowsNotFound() {
        UUID id = UUID.randomUUID();
        when(foodItemRepository.findActiveByIdWithNutrition(id)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> foodItemService.getById(id));
    }
}
