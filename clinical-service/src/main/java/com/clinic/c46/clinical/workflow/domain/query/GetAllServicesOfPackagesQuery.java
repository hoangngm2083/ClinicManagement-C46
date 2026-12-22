package com.clinic.c46.clinical.workflow.domain.query;

import lombok.Builder;

import java.util.Set;

@Builder
public record GetAllServicesOfPackagesQuery(Set<String> packageIds) {
}
