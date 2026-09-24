package com.clinic.c46.organization.auth.application.service;

import com.clinic.c46.organization.auth.application.port.in.EmailVerificationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    @Override
    public boolean validateOTP(String otpClient, String otpServer) {
        return otpServer.equals(otpClient);
    }

    @Override
    public String buildCallbackUrl(String verificationId, String otp) {
        return publicBaseUrl + "/email-verification?" + "verificationId=" + verificationId + "&code=" + otp;

    }


}