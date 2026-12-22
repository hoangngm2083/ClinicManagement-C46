package com.clinic.c46.clinical.workflow.application.service;

import com.clinic.c46.clinical.workflow.application.dto.PackageRepDto;
import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.PackageRepView;
import com.clinic.c46.platform.starter.helper.SpecificationBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PackageViewReader {

    private final PackageRepViewRepository packageRepViewRepository;
    private final ServiceMapper serviceMapper;
    private final SpecificationBuilder specificationBuilder;

    /** Packages that still exist; ids that are unknown or deleted are silently left out. */
    public List<PackageRepDto> findActiveByIds(Collection<String> packageIds) {
        if (packageIds.isEmpty()) {
            return List.of();
        }
        Specification<PackageRepView> spec = Specification.allOf(
                specificationBuilder.in("id", List.copyOf(packageIds)), specificationBuilder.notDeleted());

        return packageRepViewRepository.findAll(spec).stream()
                .map(p -> new PackageRepDto(p.getId(), p.getCurrentPrice(), p.getCurrentPriceVersion(),
                        p.getServices()
                                .stream()
                                .filter(service -> !service.isDeleted())
                                .map(serviceMapper::toDto).collect(Collectors.toSet())))
                .toList();
    }
}
