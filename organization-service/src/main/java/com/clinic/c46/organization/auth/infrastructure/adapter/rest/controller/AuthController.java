package com.clinic.c46.organization.auth.infrastructure.adapter.rest.controller;

import com.clinic.c46.organization.auth.application.dto.AccountInfo;
import com.clinic.c46.organization.auth.application.dto.CreateAccountInput;
import com.clinic.c46.organization.auth.application.dto.IssuedTokens;
import com.clinic.c46.organization.auth.application.dto.LoginInput;
import com.clinic.c46.organization.auth.application.port.in.AuthService;
import com.clinic.c46.organization.auth.infrastructure.adapter.rest.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Authentication APIs for account creation, login, and token refresh")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Create new account (Admin only)",
        description = "Register a new account for an existing staff member. Only accessible by ADMIN role.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<Void> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        authService.registerAccount(
                new CreateAccountInput(request.getAccountName(), request.getPassword(), request.getStaffId()));

        // Accepted, not created: the account row is written by a projection a moment after the command is handled.
        return ResponseEntity.accepted()
                .build();
    }

    @PostMapping("/login")
    @Operation(
        summary = "Login",
        description = "Login with account credentials and receive access and refresh tokens. Copy the 'token' from response to use in Authorize button above.",
        security = {}
    )
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        IssuedTokens tokens = authService.login(new LoginInput(request.getAccountName(), request.getPassword()));
        return ResponseEntity.ok(toAuthResponse(tokens));
    }

    @PostMapping("/refresh")
    @Operation(
        summary = "Refresh token",
        description = "Get a new access token using refresh token",
        security = {}
    )
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        IssuedTokens tokens = authService.refreshToken(request.getRefreshToken());
        return ResponseEntity.ok(toAuthResponse(tokens));
    }

    @GetMapping("/me")
    @Operation(
        summary = "Get current account info",
        description = "Get current authenticated user's account information from bearer token. Requires authentication.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<AccountInfoResponse> getCurrentAccount(Authentication authentication) {
        AccountInfo info = authService.getCurrentAccount(authentication.getName());

        return ResponseEntity.ok(AccountInfoResponse.builder()
                .accountId(info.accountId())
                .accountName(info.accountName())
                .staffId(info.staffId())
                .role(info.role())
                .build());
    }

    private static AuthResponse toAuthResponse(IssuedTokens tokens) {
        return AuthResponse.builder()
                .token(tokens.accessToken())
                .refreshToken(tokens.refreshToken())
                .build();
    }
}
