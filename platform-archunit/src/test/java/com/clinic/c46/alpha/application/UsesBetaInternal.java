package com.clinic.c46.alpha.application;

import com.clinic.c46.beta.internal.BetaService;

/** Reaches into another context beyond its contract: breaks R8. */
public class UsesBetaInternal {
    BetaService service;
}
