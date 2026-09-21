package com.clinic.c46.booking.catalog.domain.query;

import lombok.Builder;

import java.util.Set;

@Builder
public record GetExistingMedicalServiceIdsQuery(Set<String> serviceIds) {
}
