package com.clinic.c46.clinical.workflow.domain.query;

import java.util.Set;

public record GetAllPackageByIdsQuery(Set<String> packageIds) {
}
