package com.clinic.c46.booking.billing.application.service;

import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import com.clinic.c46.booking.contract.event.InvoiceCreatedEvent.PackageSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/** Freezes the packages of an invoice at the moment it is issued. */
@Component
@RequiredArgsConstructor
public class PackageSnapshots {

    private final PackageLookup packageLookup;

    /** Fails rather than bill a package the catalog cannot price. */
    public List<PackageSnapshot> of(Set<String> packageIds) {
        List<PackageSummary> packages = packageLookup.findAllByIds(packageIds);
        if (packages.size() != packageIds.size() || packages.stream().anyMatch(p -> p.price() == null)) {
            throw new IllegalStateException("Cannot price every package of " + packageIds);
        }
        return packages.stream()
                .map(p -> new PackageSnapshot(p.id(), p.name(), p.price(), p.priceVersion()))
                .toList();
    }
}
