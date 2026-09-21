package com.clinic.c46.identity.auth.application.service;

import com.clinic.c46.identity.auth.infrastructure.adapter.in.web.dto.AccountInfoResponse;
import com.clinic.c46.identity.auth.infrastructure.adapter.in.web.dto.AuthResponse;
import com.clinic.c46.identity.auth.infrastructure.adapter.in.web.dto.CreateAccountRequest;
import com.clinic.c46.identity.auth.infrastructure.adapter.in.web.dto.LoginRequest;

public interface AuthService {
    AuthResponse createAccount(CreateAccountRequest request);
    AuthResponse login(LoginRequest request);
    AuthResponse refreshToken(String refreshToken);
    AccountInfoResponse getCurrentAccount(String accountName);
}
