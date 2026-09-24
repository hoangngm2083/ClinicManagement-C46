package com.clinic.c46.organization.auth.application.port.out;

import com.clinic.c46.organization.auth.infrastructure.adapter.persistence.jpa.projection.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountRepository extends JpaRepository<Account, Integer> {
    
    Optional<Account> findByAccountNameAndIsDeletedFalse(String accountName);
    
    boolean existsByAccountName(String accountName);
}
