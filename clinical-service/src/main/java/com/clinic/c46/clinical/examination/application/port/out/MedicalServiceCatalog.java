package com.clinic.c46.clinical.examination.application.port.out;

import java.util.concurrent.CompletableFuture;

/** Whether a medical service exists, which booking owns. Advisory only, same as {@link com.clinic.c46.clinical.application.port.out.StaffDirectory}. */
public interface MedicalServiceCatalog {

    CompletableFuture<Boolean> exists(String serviceId);
}
