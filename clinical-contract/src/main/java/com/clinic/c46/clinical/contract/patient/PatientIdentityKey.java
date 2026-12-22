package com.clinic.c46.clinical.contract.patient;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

/**
 * How a person is recognised: full name and phone number. Shared, because a booking that is still pending has to
 * match its own temporary rows the same way clinical matches its records.
 */
public final class PatientIdentityKey {

    private PatientIdentityKey() {
    }

    /** Empty when either part is missing: such a person is never matched with anyone. */
    public static Optional<String> of(String name, String phone) {
        if (name == null || phone == null) {
            return Optional.empty();
        }
        String person = Normalizer.normalize(name, Normalizer.Form.NFC)
                .strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
        String digits = phone.replaceAll("\\D", "");
        if (phone.strip().startsWith("+84")) {
            digits = "0" + digits.substring(2);
        }
        return person.isEmpty() || digits.isEmpty() ? Optional.empty() : Optional.of(person + "|" + digits);
    }
}
