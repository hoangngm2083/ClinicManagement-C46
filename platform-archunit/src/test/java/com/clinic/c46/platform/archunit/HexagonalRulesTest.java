package com.clinic.c46.platform.archunit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.lang.ArchRule;
import java.net.URI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Every rule may match nothing, so each case also proves that its fixtures were really imported. */
class HexagonalRulesTest {

    private static JavaClasses fixtures(String... packages) {
        JavaClasses classes = new ClassFileImporter().importPackages(packages);
        assertFalse(classes.isEmpty(), "fixtures were not imported");
        return classes;
    }

    private static Location at(String uri) {
        return Location.of(URI.create(uri));
    }

    private static String violation(ArchRule rule, JavaClasses classes) {
        return assertThrows(AssertionError.class, () -> rule.check(classes)).getMessage();
    }

    @Test
    @DisplayName("R1 rejects a domain class that depends on infrastructure")
    void layerDependenciesRejectsDomainToInfrastructure() {
        String message = violation(HexagonalRules.LAYER_DEPENDENCIES, fixtures("com.clinic.c46.alpha"));

        assertTrue(message.contains("LeakyDomain"), message);
    }

    @Test
    @DisplayName("R1 accepts dependencies that point inward")
    void layerDependenciesAcceptsInwardDependencies() {
        assertDoesNotThrow(() -> HexagonalRules.LAYER_DEPENDENCIES.check(fixtures("com.clinic.c46.gamma")));
    }

    @Test
    @DisplayName("R1 lets the application read read-model projections but not reach into an adapter")
    void layerDependenciesAllowsProjectionsOnly() {
        String message = violation(HexagonalRules.LAYER_DEPENDENCIES, fixtures("com.clinic.c46.delta"));

        assertTrue(message.contains("UsesAdapter"), message);
        assertFalse(message.contains("ReadsProjection"), message);
    }

    @Test
    @DisplayName("R8 rejects a dependency on another context's internals")
    void noCrossContextDependencyRejectsForeignInternals() {
        String message = violation(HexagonalRules.NO_CROSS_CONTEXT_DEPENDENCY, fixtures("com.clinic.c46.alpha"));

        assertTrue(message.contains("UsesBetaInternal"), message);
        assertFalse(message.contains("UsesSharedApi"), message);
    }

    @Test
    @DisplayName("R8 accepts another context's contract and platform.starter")
    void noCrossContextDependencyAcceptsContractsAndStarter() {
        JavaClasses shared = fixtures("com.clinic.c46.alpha.application")
                .that(DescribedPredicate.describe(
                        "is UsesSharedApi", (JavaClass type) -> type.getSimpleName().equals("UsesSharedApi")));

        assertFalse(shared.isEmpty(), "UsesSharedApi fixture was not found");
        assertDoesNotThrow(() -> HexagonalRules.NO_CROSS_CONTEXT_DEPENDENCY.check(shared));
    }

    @Test
    @DisplayName("shared modules are excluded whether they are directories or jars, service classes are kept")
    void excludeSharedModulesFiltersContractsAndStarter() {
        ExcludeSharedModules option = new ExcludeSharedModules();

        assertTrue(option.includes(
                at("file:/w/booking-service/target/classes/com/clinic/c46/booking/A.class")));
        assertFalse(option.includes(
                at("file:/w/platform-contract/target/classes/com/clinic/c46/platform/contract/B.class")));
        assertFalse(option.includes(
                at("jar:file:/m2/organization-contract.jar!/com/clinic/c46/organization/contract/event/C.class")));
        assertFalse(option.includes(
                at("jar:file:/m2/platform-starter.jar!/com/clinic/c46/platform/starter/D.class")));
    }

    @Test
    @DisplayName("R12 reports each misplaced or non-final class")
    void namingConventionsReportsEveryViolation() {
        String message = violation(HexagonalRules.NAMING_CONVENTIONS, fixtures("com.clinic.c46.naming.bad"));

        assertTrue(message.contains("MisplacedAggregate"), message);
        assertTrue(message.contains("LooseEvent"), message);
        assertTrue(message.contains("MisplacedQueryHandler"), message);
    }

    @Test
    @DisplayName("R12 accepts correctly named and placed classes")
    void namingConventionsAcceptsConformingClasses() {
        assertDoesNotThrow(() -> HexagonalRules.NAMING_CONVENTIONS.check(fixtures("com.clinic.c46.naming.good")));
    }

    @Test
    @DisplayName("R13 rejects a *Command class living in a ..contract.. package")
    void contractsHaveNoCommandsRejectsACommandInContract() {
        String message = violation(HexagonalRules.CONTRACTS_HAVE_NO_COMMANDS, fixtures("com.clinic.c46.beta"));

        assertTrue(message.contains("BetaCommand"), message);
    }

    @Test
    @DisplayName("R13 does not flag the two documented exceptions even though they live in contract")
    void contractsHaveNoCommandsAcceptsTheDocumentedExceptions() {
        String message = violation(HexagonalRules.CONTRACTS_HAVE_NO_COMMANDS, fixtures("com.clinic.c46.beta"));

        assertFalse(message.contains("SendOTPVerificationCommand"), message);
    }

    @Test
    @DisplayName("R14 rejects a policy that sends another context's command")
    void policiesOnlyCommandTheirOwnContextRejectsAForeignCommand() {
        String message = violation(HexagonalRules.POLICIES_ONLY_COMMAND_THEIR_OWN_CONTEXT,
                fixtures("com.clinic.c46.alpha", "com.clinic.c46.beta"));

        assertTrue(message.contains("BadPolicy"), message);
        assertFalse(message.contains("GoodPolicy"), message);
    }

    @Test
    @DisplayName("R14 also reaches a policy that lives outside ..application.policy..")
    void policiesOnlyCommandTheirOwnContextReachesAdapterPolicies() {
        String message = violation(HexagonalRules.POLICIES_ONLY_COMMAND_THEIR_OWN_CONTEXT,
                fixtures("com.clinic.c46.epsilon", "com.clinic.c46.beta"));

        assertTrue(message.contains("OutsideAreaPolicy"), message);
    }

    @Test
    @DisplayName("R14 does not flag a policy sending one of the two documented capability commands")
    void policiesOnlyCommandTheirOwnContextAcceptsTheDocumentedExceptions() {
        String message = violation(HexagonalRules.POLICIES_ONLY_COMMAND_THEIR_OWN_CONTEXT,
                fixtures("com.clinic.c46.epsilon", "com.clinic.c46.beta"));

        assertFalse(message.contains("SanctionedPolicy"), message);
    }

    @Test
    @DisplayName("R15 rejects an application class naming another context's query")
    void applicationAsksThroughPortsRejectsAForeignQuery() {
        String message = violation(HexagonalRules.APPLICATION_ASKS_THROUGH_PORTS,
                fixtures("com.clinic.c46.alpha", "com.clinic.c46.beta"));

        assertTrue(message.contains("AsksBeta"), message);
    }

    @Test
    @DisplayName("R16 rejects an event handler that asks through the QueryGateway")
    void projectorsDoNotCallOutRejectsAQueryingProjector() {
        String message = violation(HexagonalRules.PROJECTORS_DO_NOT_CALL_OUT, fixtures("com.clinic.c46.zeta"));

        assertTrue(message.contains("CallingProjector"), message);
        assertFalse(message.contains("LocalProjector"), message);
    }
}
