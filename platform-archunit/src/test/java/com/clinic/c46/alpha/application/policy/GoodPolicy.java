package com.clinic.c46.alpha.application.policy;

import com.clinic.c46.alpha.domain.command.AlphaCommand;

/** Reacts to another context's event but only sends its own context's command: satisfies R14. */
public class GoodPolicy {
    AlphaCommand command;
}
