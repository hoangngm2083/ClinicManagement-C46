package com.clinic.c46.alpha.application;

import com.clinic.c46.beta.contract.BetaEvent;
import com.clinic.c46.platform.starter.Helper;

/** Contracts and platform.starter are the only shared surface: allowed by R8. */
public class UsesSharedApi {
    BetaEvent event;
    Helper helper;
}
