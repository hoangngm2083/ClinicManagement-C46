package com.clinic.c46.booking.catalog.domain.query;


import com.clinic.c46.platform.starter.helper.SortDirection;
import lombok.Builder;

@Builder
public record GetAllPackagesQuery(int page, int size, String keyword, String sortBy, SortDirection sort) {
}
