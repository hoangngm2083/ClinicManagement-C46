package com.clinic.c46.organization.auth.infrastructure.security;

import com.clinic.c46.organization.auth.application.port.out.AccountRepository;
import com.clinic.c46.organization.auth.infrastructure.adapter.persistence.jpa.projection.Account;
import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.application.port.in.StaffRoles;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    
    private final AccountRepository accountRepository;
    private final StaffRoles staffRoles;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Account account = accountRepository.findByAccountNameAndIsDeletedFalse(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        
        return User.builder()
                .username(account.getAccountName())
                .password(account.getPassword())
                .authorities(authoritiesOf(account))
                .build();
    }

    /** Same source as the token: the role belongs to the staff member, not to the login. */
    private Collection<? extends GrantedAuthority> authoritiesOf(Account account) {
        return staffRoles.roleOf(account.getStaffId())
                .map(CustomUserDetailsService::authority)
                .map(Collections::singletonList)
                .orElseGet(Collections::emptyList);
    }

    private static GrantedAuthority authority(Role role) {
        return new SimpleGrantedAuthority("ROLE_" + role.name());
    }
}
