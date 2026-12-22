package com.clinic.c46.clinical.workflow.application.dto;

import com.fasterxml.jackson.databind.JsonNode;

/** What an examination shows about a service: its name and the form its result is filled in. */
public record ServiceForm(String name, JsonNode formTemplate) {
}
