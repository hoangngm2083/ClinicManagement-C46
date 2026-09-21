package com.clinic.c46.clinical.workflow.application.query;

import java.util.Set;

public record GetAllPackageByIdsQuery(Set<String> packageIds) {
}
