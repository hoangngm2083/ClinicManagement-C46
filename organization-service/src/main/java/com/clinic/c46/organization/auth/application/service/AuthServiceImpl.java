package com.clinic.c46.organization.auth.application.service;

import com.clinic.c46.organization.auth.application.dto.AccountInfo;
import com.clinic.c46.organization.auth.application.dto.CreateAccountInput;
import com.clinic.c46.organization.auth.application.dto.IssuedTokens;
import com.clinic.c46.organization.auth.application.dto.LoginInput;
import com.clinic.c46.organization.auth.application.port.in.AuthService;
import com.clinic.c46.organization.auth.application.port.out.AccountRepository;
import com.clinic.c46.organization.auth.application.port.out.TokenIssuer;
import com.clinic.c46.organization.auth.domain.command.CreateAccountCommand;
import com.clinic.c46.organization.auth.domain.service.PasswordHasher;
import com.clinic.c46.organization.auth.infrastructure.adapter.persistence.jpa.projection.Account;
import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.application.port.in.StaffRoles;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final CommandGateway commandGateway;
    private final AccountRepository accountRepository;
    private final PasswordHasher passwordHasher;
    private final TokenIssuer tokenIssuer;
    private final StaffRoles staffRoles;

    @Override
    public void registerAccount(CreateAccountInput input) {
        commandGateway.sendAndWait(CreateAccountCommand.builder()
                .accountName(input.accountName())
                .password(input.password())
                .staffId(input.staffId())
                .build());

        log.info("Account requested for: {}", input.accountName());
    }

    @Override
    public IssuedTokens login(LoginInput input) {
        Account account = accountRepository.findByAccountNameAndIsDeletedFalse(input.accountName())
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));

        if (!passwordHasher.matches(input.password(), account.getPassword())) {
            throw new IllegalArgumentException("Invalid credentials");
        }

        log.info("User logged in successfully: {}", account.getAccountName());

        return tokensFor(account);
    }

    @Override
    public IssuedTokens refreshToken(String refreshToken) {
        String accountName = tokenIssuer.accountNameOfValidRefreshToken(refreshToken)
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));

        Account account = accountRepository.findByAccountNameAndIsDeletedFalse(accountName)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));

        log.info("Token refreshed for user: {}", accountName);

        // The role is read again rather than copied out of the old token, so a change of role takes
        // effect on the next refresh instead of lasting as long as the session.
        return new IssuedTokens(accessTokenFor(account), refreshToken);
    }

    @Override
    public AccountInfo getCurrentAccount(String accountName) {
        Account account = accountRepository.findByAccountNameAndIsDeletedFalse(accountName)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));

        log.info("Retrieved account info for: {}", accountName);

        return new AccountInfo(account.getAccountId(), account.getAccountName(), account.getStaffId(),
                roleOf(account));
    }

    private IssuedTokens tokensFor(Account account) {
        return new IssuedTokens(accessTokenFor(account), tokenIssuer.refreshTokenFor(account.getAccountName()));
    }

    private String accessTokenFor(Account account) {
        return tokenIssuer.accessTokenFor(account.getAccountName(), account.getAccountId(), account.getStaffId(),
                roleOf(account));
    }

    /**
     * An account has no role of its own: it borrows the one of the staff member it belongs to. An
     * account with no staff link therefore carries no authority at all, which is the safe answer.
     */
    private Role roleOf(Account account) {
        return staffRoles.roleOf(account.getStaffId())
                .orElse(null);
    }
}
