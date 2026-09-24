package com.clinic.c46.organization.auth.application.port.in;

public interface EmailVerificationService {
    boolean validateOTP(String otpClient, String otpServer);

    String buildCallbackUrl(String verificationId, String otp);

}
