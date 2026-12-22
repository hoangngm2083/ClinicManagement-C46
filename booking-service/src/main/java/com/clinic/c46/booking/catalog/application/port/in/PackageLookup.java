package com.clinic.c46.booking.catalog.application.port.in;

import com.clinic.c46.booking.catalog.application.dto.PackageSummary;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PackageLookup {
    boolean exists(String packageId);

    Optional<PackageSummary> find(String packageId);

    /** Ids with no package are simply absent from the result. */
    List<PackageSummary> findAllByIds(Collection<String> packageIds);

    List<PackageSummary> findAll();
}
