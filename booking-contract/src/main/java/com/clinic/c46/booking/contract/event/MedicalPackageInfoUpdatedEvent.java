package com.clinic.c46.booking.contract.event;

import lombok.Builder;

import java.util.Set;

@Builder
public record MedicalPackageInfoUpdatedEvent(String medicalPackageId, String name, String description,
                                             Set<String> serviceIds, String image) {
}
