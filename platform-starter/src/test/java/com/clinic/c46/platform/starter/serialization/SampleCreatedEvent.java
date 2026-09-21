package com.clinic.c46.platform.starter.serialization;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.Set;

/** Mirrors the shapes real events use: a collection, a {@link JsonNode} and a nested object. */
public record SampleCreatedEvent(String id, Set<String> serviceIds, JsonNode formTemplate, Price price) {

    public record Price(int version, BigDecimal amount) {
    }
}
