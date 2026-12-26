package com.calorie.management.controller;

import com.calorie.management.auth.service.CustomUserDetails;
import com.calorie.management.dto.WeightLogListResponse;
import com.calorie.management.dto.WeightLogRequest;
import com.calorie.management.dto.WeightLogResponse;
import com.calorie.management.service.WeightLogService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Weight Progress")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/weight-logs")
@RequiredArgsConstructor
public class WeightLogController {

    private final WeightLogService weightLogService;

    @GetMapping
    public ResponseEntity<WeightLogListResponse> list(
            @RequestParam(required = false) Integer days,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(weightLogService.list(principal.getUser().getId(), days));
    }

    @PostMapping
    public ResponseEntity<WeightLogResponse> upsert(
            @Valid @RequestBody WeightLogRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(weightLogService.upsert(principal.getUser().getId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        weightLogService.delete(principal.getUser().getId(), id);
        return ResponseEntity.noContent().build();
    }
}
