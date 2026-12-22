package com.clinic.c46.clinical.contract.query;

/** Who, if anyone, is already known under this name and phone number. */
public record FindPatientIdByIdentityQuery(String name, String phone) {
}
