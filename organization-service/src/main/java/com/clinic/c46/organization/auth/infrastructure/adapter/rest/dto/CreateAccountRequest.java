package com.clinic.c46.organization.auth.infrastructure.adapter.rest.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateAccountRequest {
    
    @NotBlank(message = "Account name is required")
    @Email(message = "Account name is the staff email")
    @Size(min = 3, max = 50, message = "Account name must be between 3 and 50 characters")
    private String accountName;
    
    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;
    
    private String staffId;
}
