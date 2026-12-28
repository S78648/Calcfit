package com.calorie.management.controller;

import com.calorie.management.auth.service.CustomUserDetails;
import com.calorie.management.dto.AccountExportResponse;
import com.calorie.management.service.AccountService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Account & Privacy")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/users/me")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping("/export")
    public ResponseEntity<AccountExportResponse> exportData(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(accountService.exportData(principal.getUser().getId()));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        accountService.deleteAccount(principal.getUser().getId());
        return ResponseEntity.noContent().build();
    }
}
