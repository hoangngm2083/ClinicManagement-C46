package com.clinic.c46.platform.starter.helper;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum SortDirection {
    ASC("asc"), DESC("desc");
    private final String value;
}