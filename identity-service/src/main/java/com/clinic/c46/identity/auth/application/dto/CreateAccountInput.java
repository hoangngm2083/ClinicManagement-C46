package com.clinic.c46.identity.auth.application.dto;

/** A request to create a login, in the words of the use case rather than of HTTP. */
public record CreateAccountInput(String accountName, String password, String staffId) {
}
