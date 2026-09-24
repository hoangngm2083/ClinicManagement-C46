package com.clinic.c46.alpha.application.policy;

import com.clinic.c46.beta.contract.BetaCommand;

/** Reacts to another context's event but sends that context's own command: breaks R14. */
public class BadPolicy {
    BetaCommand command;
}
