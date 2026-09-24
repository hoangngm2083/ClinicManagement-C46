package com.clinic.c46.organization.infrastructure.config;

import com.clinic.c46.organization.auth.application.port.out.AccountRepository;
import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.organization.staff.application.dto.CreateStaffInput;
import com.clinic.c46.organization.staff.application.port.in.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds the first administrator so the system can be logged into at all.
 *
 * <p>It goes through {@code StaffService} like any other staff member rather than writing the
 * account table: a role belongs to a staff record, so an account with no staff behind it would have
 * no authority and could not create the others.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminAccountInitializer implements CommandLineRunner {

    /** The login name is the email, so seeding the admin means seeding this address. */
    private static final String ADMIN_EMAIL = "admin@clinic.local";

    private final AccountRepository accountRepository;
    private final StaffService staffService;

    @Override
    public void run(String... args) {
        if (accountRepository.existsByAccountName(ADMIN_EMAIL)) {
            log.info("Admin account already exists. Skipping initialization.");
            return;
        }

        CreateStaffInput request = new CreateStaffInput("Administrator", ADMIN_EMAIL, "", "System administrator", "",
                Role.ADMIN.getCode(), "", "", "admin123");

        try {
            String staffId = staffService.createStaff(request)
                    .join();
            log.info("Admin staff and account created. Username: {}, staffId: {}", ADMIN_EMAIL, staffId);
            log.warn("SECURITY WARNING: change the default admin password after the first login");
        } catch (Exception e) {
            // The account row is written by a projection, so a restart can arrive before it exists.
            // Losing this race must not stop the service from starting; the next start seeds it.
            log.warn("Could not seed the admin account, will try again on the next start: {}", e.getMessage());
        }
    }
}
