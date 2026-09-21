package com.clinic.c46.booking.contract.query;

import lombok.Builder;

import java.util.Set;

@Builder
public record GetAllPackagesInIdsQuery(Set<String> ids) {
}

