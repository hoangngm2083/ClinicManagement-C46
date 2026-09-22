package com.clinic.c46.booking.catalog.application.port.in;

import com.clinic.c46.booking.catalog.domain.command.CreateMedicalServiceCommand;
import com.clinic.c46.booking.catalog.domain.command.DeleteMedicalServiceCommand;
import com.clinic.c46.booking.catalog.domain.command.UpdateMedicalServiceInfoCommand;

public interface MedicalServiceService {

    void create(CreateMedicalServiceCommand cmd);

    void update(UpdateMedicalServiceInfoCommand cmd);

    void delete(DeleteMedicalServiceCommand cmd);

    java.util.concurrent.CompletableFuture<byte[]> exportServices(com.clinic.c46.booking.catalog.domain.query.GetAllMedicalServicesQuery query);
}
