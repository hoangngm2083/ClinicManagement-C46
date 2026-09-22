package com.clinic.c46.identity.auth.application.port.in;

public interface EmailVerificationService {
    String generateOTP();

    boolean validateOTP(String otpClient, String otpServer);

    String buildCallbackUrl(String verificationId, String otp);

}
