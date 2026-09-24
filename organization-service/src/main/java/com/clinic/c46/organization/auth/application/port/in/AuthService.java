package com.clinic.c46.organization.auth.application.port.in;

import com.clinic.c46.organization.auth.application.dto.AccountInfo;
import com.clinic.c46.organization.auth.application.dto.CreateAccountInput;
import com.clinic.c46.organization.auth.application.dto.IssuedTokens;
import com.clinic.c46.organization.auth.application.dto.LoginInput;

public interface AuthService {

    /**
     * Creates the login of a staff member.
     *
     * <p>Returns nothing and issues no token: the account is written by a projection, so it exists a moment after
     * this returns, and the person who will use it is not the person calling.
     */
    void registerAccount(CreateAccountInput input);

    IssuedTokens login(LoginInput input);

    IssuedTokens refreshToken(String refreshToken);

    AccountInfo getCurrentAccount(String accountName);
}
