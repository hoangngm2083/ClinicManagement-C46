package com.clinic.c46.clinical.workflow.application.service;

import com.clinic.c46.clinical.workflow.application.dto.ServiceForm;
import com.clinic.c46.clinical.workflow.application.port.in.ServiceCatalogLookup;
import com.clinic.c46.clinical.workflow.application.port.out.ServiceRepViewRepository;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.ServiceRepView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ServiceCatalogLookupImpl implements ServiceCatalogLookup {

    private final ServiceRepViewRepository services;

    @Override
    public boolean exists(String serviceId) {
        return services.existsById(serviceId);
    }

    @Override
    public Map<String, ServiceForm> findForms(Collection<String> serviceIds) {
        return services.findAllById(serviceIds)
                .stream()
                .collect(Collectors.toMap(ServiceRepView::getId,
                        service -> new ServiceForm(service.getName(), service.getFormTemplate())));
    }
}
