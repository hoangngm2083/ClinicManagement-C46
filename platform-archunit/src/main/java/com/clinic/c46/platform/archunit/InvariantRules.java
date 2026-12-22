package com.clinic.c46.platform.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Rules every service already satisfies, so none of them freezes these. Included with
 * {@code @ArchTest static final ArchTests invariants = ArchTests.in(InvariantRules.class);}.
 */
public final class InvariantRules {

    private InvariantRules() {}

    @ArchTest
    static final ArchRule domainIsWebFree = HexagonalRules.DOMAIN_IS_WEB_FREE;

    @ArchTest
    static final ArchRule applicationIsWebFree = HexagonalRules.APPLICATION_IS_WEB_FREE;

    @ArchTest
    static final ArchRule noCrossContextDependency = HexagonalRules.NO_CROSS_CONTEXT_DEPENDENCY;

    @ArchTest
    static final ArchRule noTransactionalInDomain = HexagonalRules.NO_TRANSACTIONAL_IN_DOMAIN;

    @ArchTest
    static final ArchRule gatewaysNotInDomain = HexagonalRules.GATEWAYS_NOT_IN_DOMAIN;

    @ArchTest
    static final ArchRule eventHandlersPinTheirProcessingGroup = HexagonalRules.EVENT_HANDLERS_PIN_THEIR_PROCESSING_GROUP;

    @ArchTest
    static final ArchRule contractsHaveNoCommands = HexagonalRules.CONTRACTS_HAVE_NO_COMMANDS;

    @ArchTest
    static final ArchRule policiesOnlyCommandTheirOwnContext = HexagonalRules.POLICIES_ONLY_COMMAND_THEIR_OWN_CONTEXT;

    @ArchTest
    static final ArchRule applicationAsksThroughPorts = HexagonalRules.APPLICATION_ASKS_THROUGH_PORTS;

    @ArchTest
    static final ArchRule projectorsDoNotCallOut = HexagonalRules.PROJECTORS_DO_NOT_CALL_OUT;

    /** Every rule allows an empty match, so a wrong {@code packages} value would otherwise pass silently. */
    @ArchTest
    static void analyzedClassesAreNotEmpty(JavaClasses classes) {
        if (classes.isEmpty()) {
            throw new AssertionError("@AnalyzeClasses imported no classes: check its packages and import options");
        }
    }
}
