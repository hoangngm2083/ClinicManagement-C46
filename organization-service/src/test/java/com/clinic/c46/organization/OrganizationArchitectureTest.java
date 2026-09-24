package com.clinic.c46.organization;

import static com.tngtech.archunit.library.freeze.FreezingArchRule.freeze;

import com.clinic.c46.platform.archunit.ExcludeSharedModules;
import com.clinic.c46.platform.archunit.HexagonalRules;
import com.clinic.c46.platform.archunit.InvariantRules;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Rules wrapped in {@code freeze(...)} tolerate the violations recorded in {@code src/test/resources/archunit_store}
 * and fail on new ones; drop the wrapper once a rule's store is empty.
 */
@AnalyzeClasses(
        packages = "com.clinic.c46.organization",
        importOptions = {ImportOption.DoNotIncludeTests.class, ExcludeSharedModules.class})
class OrganizationArchitectureTest {

    @ArchTest
    static final ArchTests invariants = ArchTests.in(InvariantRules.class);

    @ArchTest
    static final ArchRule layerDependencies = HexagonalRules.LAYER_DEPENDENCIES;

    @ArchTest
    static final ArchRule domainIsPersistenceFree = freeze(HexagonalRules.DOMAIN_IS_PERSISTENCE_FREE);

    @ArchTest
    static final ArchRule springDataRepositoriesArePorts =
            HexagonalRules.SPRING_DATA_REPOSITORIES_ARE_PORTS;

    @ArchTest
    static final ArchRule entitiesLiveInInfrastructure = HexagonalRules.ENTITIES_LIVE_IN_INFRASTRUCTURE;

    @ArchTest
    static final ArchRule controllersLiveInWebAdapter = HexagonalRules.CONTROLLERS_LIVE_IN_WEB_ADAPTER;

    @ArchTest
    static final ArchRule noFieldInjection = HexagonalRules.NO_FIELD_INJECTION;

    @ArchTest
    static final ArchRule namingConventions = HexagonalRules.NAMING_CONVENTIONS;

    @ArchTest
    static final ArchRule portInSignaturesStayInside = HexagonalRules.PORT_IN_SIGNATURES_STAY_INSIDE;

    @ArchTest
    static final ArchRule queryHandlersDelegate = HexagonalRules.QUERY_HANDLERS_DELEGATE;
}
