package com.clinic.c46.booking.catalog.application.service;

import com.clinic.c46.booking.catalog.domain.command.CreateMedicalPackageCommand;
import com.clinic.c46.booking.catalog.domain.command.DeleteMedicalPackageCommand;
import com.clinic.c46.booking.catalog.domain.command.UpdateMedicalPackageInfoCommand;
import com.clinic.c46.booking.catalog.domain.command.UpdateMedicalPackagePriceCommand;

public interface MedicalPackageService {
    void createPackage(CreateMedicalPackageCommand cmd);

    void updatePrice(UpdateMedicalPackagePriceCommand cmd);

    void updateInfo(UpdateMedicalPackageInfoCommand cmd);

    void delete(DeleteMedicalPackageCommand cmd);

    java.util.concurrent.CompletableFuture<byte[]> exportPackages(com.clinic.c46.booking.catalog.domain.query.GetAllPackagesQuery query);
}
