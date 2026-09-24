package com.clinic.c46.organization.auth.infrastructure.security;

import com.clinic.c46.organization.auth.domain.service.OtpGenerator;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class SecureRandomOtpGenerator implements OtpGenerator {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int LOWER = 100_000;
    private static final int UPPER_EXCLUSIVE = 1_000_000;

    @Override
    public String generate() {
        int otp = SECURE_RANDOM.nextInt(UPPER_EXCLUSIVE - LOWER) + LOWER;
        return Integer.toString(otp);
    }
}
