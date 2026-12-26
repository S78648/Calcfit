package com.calorie.management.dto;

import java.math.BigDecimal;
import java.util.List;

public record WeightLogListResponse(
        BigDecimal currentWeightKg,
        BigDecimal startWeightKg,
        BigDecimal targetWeightKg,
        BigDecimal totalChangeKg,
        List<WeightLogResponse> entries
) {}
