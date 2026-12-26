package com.calorie.management.controller;

import com.calorie.management.auth.service.CustomUserDetails;
import com.calorie.management.dto.DailyWaterLogListResponse;
import com.calorie.management.dto.WaterLogRequest;
import com.calorie.management.dto.WaterLogResponse;
import com.calorie.management.service.WaterLogService;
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

@Tag(name = "Daily Water Logs")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/water-logs")
@RequiredArgsConstructor
public class WaterLogController {

    private final WaterLogService waterLogService;

    @GetMapping
    public ResponseEntity<DailyWaterLogListResponse> getByDate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return ResponseEntity.ok(waterLogService.getByDate(principal.getUser().getId(), targetDate));
    }

    @PostMapping
    public ResponseEntity<WaterLogResponse> create(
            @Valid @RequestBody WaterLogRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        WaterLogResponse created = waterLogService.create(principal.getUser().getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        waterLogService.delete(principal.getUser().getId(), id);
        return ResponseEntity.noContent().build();
    }
}
