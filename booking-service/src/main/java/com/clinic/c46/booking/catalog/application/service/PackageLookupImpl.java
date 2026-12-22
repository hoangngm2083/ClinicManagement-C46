package com.clinic.c46.booking.catalog.application.service;

import com.clinic.c46.booking.catalog.application.dto.PackageSummary;
import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import com.clinic.c46.booking.catalog.application.port.out.MedicalPackageViewRepository;
import com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection.MedicalPackageView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PackageLookupImpl implements PackageLookup {

    private final MedicalPackageViewRepository packageRepository;

    @Override
    public boolean exists(String packageId) {
        return packageRepository.existsById(packageId);
    }

    @Override
    public Optional<PackageSummary> find(String packageId) {
        return packageRepository.findById(packageId).map(this::toSummary);
    }

    @Override
    public List<PackageSummary> findAllByIds(Collection<String> packageIds) {
        return packageRepository.findAllById(packageIds).stream().map(this::toSummary).toList();
    }

    @Override
    public List<PackageSummary> findAll() {
        return packageRepository.findAll().stream().map(this::toSummary).toList();
    }

    private PackageSummary toSummary(MedicalPackageView view) {
        return new PackageSummary(view.getId(), view.getName(), view.getCurrentPrice(), view.getCurrentPriceVersion(),
                view.getMedicalServices().stream()
                        .filter(service -> !service.isDeleted())
                        .map(service -> new PackageSummary.Service(service.getId(), service.getName()))
                        .collect(Collectors.toSet()));
    }
}
