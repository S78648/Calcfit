package com.calorie.management;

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
    @Mock
    private NutritionProfileRepository nutritionProfileRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FoodItemService foodItemService;

    private FoodItem sampleFood(String name, User owner) {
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
                .createdBy(owner)
                .build();
    }

    @Test
    void blankQueryListsVisibleItemsWithDefaultLimit() {
        UUID userId = UUID.randomUUID();
        when(foodItemRepository.findVisibleWithNutrition(eq(userId), any(Pageable.class)))
                .thenReturn(List.of(sampleFood("Yellow Dal Tadka", null)));

        List<FoodItemResponse> results = foodItemService.search(userId, "   ", null, false);

        assertEquals(1, results.size());
        assertEquals("Yellow Dal Tadka", results.get(0).name());
        assertFalse(results.get(0).isCustom());
        assertEquals(new BigDecimal("210.00"), results.get(0).caloriesKcal());
        verify(foodItemRepository).findVisibleWithNutrition(userId, PageRequest.of(0, FoodItemService.DEFAULT_LIMIT));
        verify(foodItemRepository, never()).searchVisibleByName(any(), any(), any());
    }

    @Test
    void searchEscapesSqlLikeWildcardsAndTrimsQuery() {
        UUID userId = UUID.randomUUID();
        when(foodItemRepository.searchVisibleByName(eq(userId), any(), any(Pageable.class)))
                .thenReturn(List.of());

        foodItemService.search(userId, "  100%_pure\\dal  ", 10, false);

        ArgumentCaptor<String> patternCaptor = ArgumentCaptor.forClass(String.class);
        verify(foodItemRepository).searchVisibleByName(eq(userId), patternCaptor.capture(), eq(PageRequest.of(0, 10)));
        assertEquals("%100\\%\\_pure\\\\dal%", patternCaptor.getValue());
    }

    @Test
    void customOnlyFilterQueriesUserOwnedFoods() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).build();
        when(foodItemRepository.findCustomByUserWithNutrition(eq(userId), any(Pageable.class)))
                .thenReturn(List.of(sampleFood("Whey Shake", user)));

        List<FoodItemResponse> results = foodItemService.search(userId, "", 15, true);

        assertEquals(1, results.size());
        assertTrue(results.get(0).isCustom());
        verify(foodItemRepository).findCustomByUserWithNutrition(userId, PageRequest.of(0, 15));
    }

    @Test
    void createCustomPersistsProfileMacrosAndOwner() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(nutritionProfileRepository.save(any(NutritionProfile.class))).thenAnswer(inv -> {
            NutritionProfile p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });
        when(foodItemRepository.save(any(FoodItem.class))).thenAnswer(inv -> {
            FoodItem f = inv.getArgument(0);
            f.setId(UUID.randomUUID());
            return f;
        });

        CreateFoodItemRequest req = new CreateFoodItemRequest(
                "  Whey Protein Scoop ",
                new BigDecimal("30"),
                "g",
                new BigDecimal("120"),
                new BigDecimal("24"),
                new BigDecimal("3"),
                new BigDecimal("1.5"),
                null
        );

        FoodItemResponse created = foodItemService.createCustom(userId, req);

        assertEquals("Whey Protein Scoop", created.name());
        assertTrue(created.isCustom());
        assertEquals(new BigDecimal("30.00"), created.referenceQuantity());
        assertEquals("g", created.referenceUnit());
        assertEquals(new BigDecimal("120.00"), created.caloriesKcal());
        assertEquals(new BigDecimal("24.00"), created.proteinG());
        assertEquals(new BigDecimal("0.00"), created.fiberG());
    }

    @Test
    void deleteCustomSoftDeletesOwnedFoodAndRejectsUnownedOrGlobal() {
        UUID userId = UUID.randomUUID();
        UUID foodId = UUID.randomUUID();
        User user = User.builder().id(userId).build();
        FoodItem owned = sampleFood("Homemade Lassi", user);
        owned.setId(foodId);

        when(foodItemRepository.findOwnedCustomById(foodId, userId)).thenReturn(Optional.of(owned));
        foodItemService.deleteCustom(userId, foodId);
        assertNotNull(owned.getDeletedAt());
        verify(foodItemRepository).save(owned);

        UUID otherId = UUID.randomUUID();
        when(foodItemRepository.findOwnedCustomById(otherId, userId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> foodItemService.deleteCustom(userId, otherId));
    }

    @Test
    void limitOutOfBoundsThrowsInvalidRequest() {
        UUID userId = UUID.randomUUID();
        assertThrows(InvalidRequestException.class, () -> foodItemService.search(userId, "dal", 0, false));
        assertThrows(InvalidRequestException.class, () -> foodItemService.search(userId, "dal", -3, false));
        assertThrows(InvalidRequestException.class, () -> foodItemService.search(userId, "dal", 51, false));
        verifyNoInteractions(foodItemRepository);
    }

    @Test
    void missingOrDeletedFoodThrowsNotFound() {
        UUID userId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(foodItemRepository.findVisibleByIdWithNutrition(id, userId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> foodItemService.getById(userId, id));
    }
}
