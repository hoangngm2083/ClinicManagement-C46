package com.clinic.c46.clinical.workflow.application.port.in;

import com.clinic.c46.clinical.workflow.application.dto.ServiceForm;

import java.util.Collection;
import java.util.Map;

/**
 * The medical services known here. A deleted service that is still referenced stays visible, so open
 * examinations keep accepting and showing results for it.
 */
public interface ServiceCatalogLookup {
    boolean exists(String serviceId);

    Map<String, ServiceForm> findForms(Collection<String> serviceIds);
}
