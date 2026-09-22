package com.clinic.c46.alpha.domain;

import com.clinic.c46.alpha.infrastructure.Adapter;

/** Domain reaching out to infrastructure: breaks R1. */
public class LeakyDomain {
    Adapter adapter;
}
