package com.clinic.c46.organization.auth.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.organization.auth.application.port.out.AccountRepository;
import com.clinic.c46.organization.auth.domain.event.AccountCreatedEvent;
import com.clinic.c46.organization.auth.infrastructure.adapter.persistence.jpa.projection.Account;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/** The only writer of the account table. */
@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.identity.auth.application.listener")
public class AccountProjector {

    private final AccountRepository accountRepository;

    @EventHandler
    public void on(AccountCreatedEvent event) {
        // The row carries a generated numeric id, so a replay would otherwise insert the account a second time.
        if (accountRepository.existsByAccountName(event.accountName())) {
            return;
        }

        accountRepository.save(Account.builder()
                .accountName(event.accountName())
                .password(event.passwordHash())
                .staffId(event.staffId())
                .build());

        log.info("Account projected: {}", event.accountName());
    }
}
