package com.clinic.c46.booking.contract.query;

import lombok.Builder;

import java.util.Set;

@Builder
public record ExistsAllServicesByIdsQuery(Set<String> serviceIds) {
}
