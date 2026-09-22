package com.clinic.c46.delta.application;

import com.clinic.c46.delta.infrastructure.adapter.persistence.jpa.projection.ReadModel;

/** The application reads its own read model directly: allowed by R1. */
public class ReadsProjection {
    ReadModel model;
}
