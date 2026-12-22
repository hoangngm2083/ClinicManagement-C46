package com.clinic.c46.booking.catalog.application.dto;

import java.math.BigDecimal;
import java.util.Set;

/** A medical package as the other areas of booking see it: current price, live services only. */
public record PackageSummary(String id, String name, BigDecimal price, int priceVersion, Set<Service> services) {

    public record Service(String id, String name) {
    }
}
