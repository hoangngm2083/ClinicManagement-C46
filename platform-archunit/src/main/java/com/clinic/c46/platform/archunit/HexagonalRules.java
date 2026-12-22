package com.clinic.c46.platform.archunit;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.nameMatching;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The architecture rules of the hexagonal layout, one constant per rule (R1-R12 in
 * {@code docs/refactor/02-step2-archunit-hexagonal.md}).
 *
 * <p>Rules are matched by package pattern, not by a service base package, so the same constants apply to every
 * service. A rule description is the key of its {@code FreezingArchRule} store entry: reword one and its frozen
 * violations are re-recorded from scratch.
 */
public final class HexagonalRules {

    private static final String ROOT = "com.clinic.c46";
    private static final Pattern CONTEXT = Pattern.compile("^" + Pattern.quote(ROOT) + "\\.([^.]+)\\.");
    private static final Pattern SHARED_API = Pattern.compile(
            "^" + Pattern.quote(ROOT) + "\\.(?:[^.]+\\.contract|platform\\.starter)(?:\\..*)?$");

    private static final String ENTITY = "jakarta.persistence.Entity";
    private static final String REST_CONTROLLER = "org.springframework.web.bind.annotation.RestController";
    private static final String AUTOWIRED = "org.springframework.beans.factory.annotation.Autowired";
    private static final String SPRING_DATA_REPOSITORY = "org.springframework.data.repository.Repository";

    /**
     * The two capability calls that stay commands across a context boundary (docs/refactor/03-step3-cross-bc-
     * commands.md#0): an OTP must never reach the event store the way a published event would, and a file upload
     * needs a synchronous answer. R13 and R14 both let them through.
     */
    private static final DescribedPredicate<JavaClass> DOCUMENTED_COMMAND_EXCEPTION =
            nameMatching(".*\\.(SendOTPVerificationCommand|UploadCsvFileCommand)").forSubtype();

    private HexagonalRules() {}

    /** R1: dependencies point inward, domain knows neither of the other two layers. */
    public static final ArchRule LAYER_DEPENDENCIES = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            // an area may not have every layer (platform's file area has no application layer)
            .withOptionalLayers(true)
            .layer("Domain").definedBy("..domain..")
            .layer("Application").definedBy("..application..")
            .layer("Infrastructure").definedBy("..infrastructure..")
            .whereLayer("Domain").mayOnlyBeAccessedByLayers("Application", "Infrastructure")
            .whereLayer("Application").mayOnlyBeAccessedByLayers("Infrastructure")
            .whereLayer("Infrastructure").mayNotBeAccessedByAnyLayer()
            // the application reads the service's own read models directly: they are the query side, not an adapter
            .ignoreDependency(resideInAPackage("..application.."),
                    resideInAPackage("..infrastructure.adapter.persistence.jpa.projection.."))
            .as("R1 layerDependencies: domain <- application <- infrastructure");

    /** R2 */
    public static final ArchRule DOMAIN_IS_PERSISTENCE_FREE = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "jakarta.persistence..", "org.springframework.data..", "org.hibernate..")
            .allowEmptyShould(true)
            .as("R2 domainIsPersistenceFree: ..domain.. must not depend on JPA, Spring Data or Hibernate");

    /** R3 */
    public static final ArchRule DOMAIN_IS_WEB_FREE = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.web..", "jakarta.servlet..")
            .allowEmptyShould(true)
            .as("R3 domainIsWebFree: ..domain.. must not depend on Spring Web or the Servlet API");

    /** R4 */
    public static final ArchRule APPLICATION_IS_WEB_FREE = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.web..")
            .allowEmptyShould(true)
            .as("R4 applicationIsWebFree: ..application.. must not depend on Spring Web");

    /**
     * R5: a Spring Data repository is an interface the application owns, Spring only supplies the implementation, so it
     * is written as an out-port instead of being wrapped by another one.
     */
    public static final ArchRule SPRING_DATA_REPOSITORIES_ARE_PORTS = classes()
            .that().areAssignableTo(SPRING_DATA_REPOSITORY)
            .should().resideInAPackage("..application.port.out..")
            .allowEmptyShould(true)
            .as("R5 springDataRepositoriesArePorts: Spring Data repositories belong in ..application.port.out..");

    /** R6 */
    public static final ArchRule ENTITIES_LIVE_IN_INFRASTRUCTURE = classes()
            .that().areAnnotatedWith(ENTITY)
            .should().resideInAPackage("..infrastructure.adapter.persistence..")
            .allowEmptyShould(true)
            .as("R6 entitiesLiveInInfrastructure: @Entity classes belong in ..infrastructure.adapter.persistence..");

    /** R7 */
    public static final ArchRule CONTROLLERS_LIVE_IN_WEB_ADAPTER = classes()
            .that().areAnnotatedWith(REST_CONTROLLER)
            .should().resideInAPackage("..infrastructure.adapter.rest..")
            .andShould().haveSimpleNameEndingWith("Controller")
            .allowEmptyShould(true)
            .as("R7 controllersLiveInWebAdapter: @RestController classes belong in ..infrastructure.adapter.rest.. "
                    + "and end with Controller");

    /**
     * R8: a context may depend on another context's {@code contract} package and on {@code platform.starter}, nothing
     * else. Both are derived from the {@code com.clinic.c46.<context>} prefix, so no per-service configuration.
     */
    public static final ArchRule NO_CROSS_CONTEXT_DEPENDENCY = classes()
            .that().resideInAPackage(ROOT + "..")
            .should(onlyDependOnOwnContextOrSharedApi())
            .allowEmptyShould(true)
            .as("R8 noCrossContextDependency: a context may only depend on other contexts through their contract");

    /**
     * R9: an aggregate models behaviour and emits events, it never dispatches messages itself. Axon's modelling
     * annotations and {@code AggregateLifecycle} stay allowed in the domain; the other layers may use the gateways
     * directly, they are Axon's own interfaces and every service is built on Axon anyway.
     */
    public static final ArchRule GATEWAYS_NOT_IN_DOMAIN = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat(nameMatching(
                    "org\\.axonframework\\.commandhandling\\.gateway\\.CommandGateway"
                            + "|org\\.axonframework\\.commandhandling\\.CommandBus"
                            + "|org\\.axonframework\\.queryhandling\\.QueryGateway"
                            + "|org\\.axonframework\\.queryhandling\\.QueryBus"
                            + "|org\\.axonframework\\.eventhandling\\.gateway\\.EventGateway"
                            + "|org\\.axonframework\\.eventhandling\\.EventBus"))
            .allowEmptyShould(true)
            .as("R9 gatewaysNotInDomain: ..domain.. must not depend on Axon gateways or buses");

    /** R10: sagas keep field injection because Axon needs transient fields there. */
    public static final ArchRule NO_FIELD_INJECTION = noFields()
            .that().areDeclaredInClassesThat().resideOutsideOfPackage("..saga..")
            .should().beAnnotatedWith(AUTOWIRED)
            .allowEmptyShould(true)
            .as("R10 noFieldInjection: use constructor injection, @Autowired fields only in sagas");

    /** R11 */
    public static final ArchRule NO_TRANSACTIONAL_IN_DOMAIN = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat(nameMatching(
                    "org\\.springframework\\.transaction\\.annotation\\.Transactional"
                            + "|jakarta\\.transaction\\.Transactional"))
            .allowEmptyShould(true)
            .as("R11 noTransactionalInDomain: ..domain.. must not use @Transactional");

    /** R12 */
    public static final ArchRule NAMING_CONVENTIONS = CompositeArchRule
            .of(classes()
                    .that().haveSimpleNameEndingWith("Aggregate")
                    .should().resideInAPackage("..domain.aggregate..")
                    .allowEmptyShould(true))
            .and(classes()
                    .that().haveSimpleNameEndingWith("Command").or().haveSimpleNameEndingWith("Event")
                    .and().areNotInterfaces().and().areNotEnums().and().doNotHaveModifier(JavaModifier.ABSTRACT)
                    .should().haveModifier(JavaModifier.FINAL)
                    .allowEmptyShould(true))
            .and(classes()
                    .that().haveSimpleNameEndingWith("QueryHandler")
                    .should().resideInAPackage("..infrastructure.adapter.axon.query..")
                    .allowEmptyShould(true))
            .as("R12 namingConventions: *Aggregate in ..domain.aggregate.., *Command and *Event final or records, "
                    + "*QueryHandler in ..infrastructure.adapter.axon.query..");

    /**
     * R18: a use-case interface speaks the application's own vocabulary, so a controller or another adapter can
     * neither leak its DTOs inwards nor receive an infrastructure type back.
     */
    public static final ArchRule PORT_IN_SIGNATURES_STAY_INSIDE = classes()
            .that().resideInAPackage("..application.port.in..")
            .should(onlyReferenceApplicationDomainOrJdkInSignatures())
            .allowEmptyShould(true)
            .as("R18 portInSignaturesStayInside: ..application.port.in.. signatures may only reference "
                    + "..application.., ..domain.., contracts, platform.starter and JDK types");

    /** R19: a query handler stays a thin adapter, the paging, specification and mapping live in the application. */
    public static final ArchRule QUERY_HANDLERS_DELEGATE = noClasses()
            .that(haveMethodAnnotatedWithAnyOf("org.axonframework.queryhandling.QueryHandler"))
            .should().dependOnClassesThat().resideInAPackage("org.springframework.data..")
            .allowEmptyShould(true)
            .as("R19 queryHandlersDelegate: a class with a @QueryHandler method must not depend on Spring Data");

    /** R20: the processing group is the checkpoint name of a projection, an implicit one changes with the package. */
    public static final ArchRule EVENT_HANDLERS_PIN_THEIR_PROCESSING_GROUP = classes()
            .that(haveMethodAnnotatedWithAnyOf(
                    "org.axonframework.eventhandling.EventHandler",
                    "org.axonframework.modelling.saga.SagaEventHandler"))
            .should().beAnnotatedWith("org.axonframework.config.ProcessingGroup")
            .allowEmptyShould(true)
            .as("R20 eventHandlersPinTheirProcessingGroup: a class with an event handler method must declare "
                    + "@ProcessingGroup");

    /**
     * R13: a contract publishes what other contexts may react to - events and queries - never a command, which is
     * an instruction to change state inside one context and stays internal (docs/refactor/03-step3-cross-bc-
     * commands.md#3.5). {@code SendOTPVerificationCommand} and {@code UploadCsvFileCommand} are the two documented
     * exceptions (same doc, section 0): an OTP must never reach the event store the way a published event would,
     * and a file upload needs a synchronous answer.
     */
    public static final ArchRule CONTRACTS_HAVE_NO_COMMANDS = classes()
            .that().haveSimpleNameEndingWith("Command")
            .and().resideInAPackage(ROOT + "..")
            .and(DescribedPredicate.not(DOCUMENTED_COMMAND_EXCEPTION))
            .should().resideOutsideOfPackage("..contract..")
            .allowEmptyShould(true)
            .as("R13 contractsHaveNoCommands: a *Command class (other than the two documented exceptions) must not "
                    + "live in a ..contract.. package");

    /**
     * R14: a policy reacts to another context's event, but a command it sends must target its own context's
     * aggregate - a command to someone else's aggregate is exactly the cross-BC command bước 3 removed
     * (docs/refactor/03-step3-cross-bc-commands.md#3.5).
     *
     * <p>Matched by name as well as by package: platform's notification policies have to live in the adapter
     * layer because they render templates, and a rule that only looked at {@code ..application.policy..} would
     * silently cover nothing there.
     */
    public static final ArchRule POLICIES_ONLY_COMMAND_THEIR_OWN_CONTEXT = classes()
            .that().resideInAPackage("..application.policy..")
            .or().haveSimpleNameEndingWith("Policy")
            .should(onlyDependOnOwnContextCommands())
            .allowEmptyShould(true)
            .as("R14 policiesOnlyCommandTheirOwnContext: a policy - in ..application.policy.. or named *Policy - "
                    + "may only depend on *Command classes from its own context");

    /**
     * R15: the application asks another context a question through its own out-port; only an adapter names the
     * other context's query. Its events stay usable, reacting to them is application work.
     */
    public static final ArchRule APPLICATION_ASKS_THROUGH_PORTS = classes()
            .that().resideInAPackage("..application..")
            .should(notDependOnAnotherContextsQueries())
            .allowEmptyShould(true)
            .as("R15 applicationAsksThroughPorts: ..application.. must not depend on another context's "
                    + "..contract.query..");

    /**
     * R16: a projector builds its read model from events and local replicas. Asking anyone else makes a rebuild
     * depend on what that someone answers today.
     */
    public static final ArchRule PROJECTORS_DO_NOT_CALL_OUT = noClasses()
            .that(haveMethodAnnotatedWithAnyOf("org.axonframework.eventhandling.EventHandler"))
            .should().dependOnClassesThat(DescribedPredicate.describe("ask outside the projector",
                    (JavaClass target) -> target.getName().equals("org.axonframework.queryhandling.QueryGateway")
                            || resideInAPackage("..adapter.external..").test(target)))
            .allowEmptyShould(true)
            .as("R16 projectorsDoNotCallOut: a class with an @EventHandler method must not depend on QueryGateway "
                    + "or ..adapter.external..");

    private static ArchCondition<JavaClass> notDependOnAnotherContextsQueries() {
        return new ArchCondition<>("not depend on another context's queries") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String ownContext = contextOf(origin.getName());
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    String targetContext = contextOf(target.getName());
                    if (target.getPackageName().contains(".contract.query")
                            && targetContext != null && !targetContext.equals(ownContext)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static DescribedPredicate<JavaClass> haveMethodAnnotatedWithAnyOf(String... annotations) {
        return new DescribedPredicate<>("have a method annotated with " + String.join(" or ", annotations)) {
            @Override
            public boolean test(JavaClass javaClass) {
                return javaClass.getMethods().stream()
                        .anyMatch(method -> Arrays.stream(annotations).anyMatch(method::isAnnotatedWith));
            }
        };
    }

    private static ArchCondition<JavaClass> onlyReferenceApplicationDomainOrJdkInSignatures() {
        return new ArchCondition<>("only reference application, domain, shared API or JDK types in method signatures") {
            @Override
            public void check(JavaClass port, ConditionEvents events) {
                for (JavaMethod method : port.getMethods()) {
                    Stream.concat(method.getParameterTypes().stream(), Stream.of(method.getReturnType()))
                            .flatMap(type -> type.getAllInvolvedRawTypes().stream())
                            .filter(type -> !isInsideApplicationVocabulary(type))
                            .distinct()
                            .forEach(type -> events.add(SimpleConditionEvent.violated(method,
                                    method.getDescription() + " references " + type.getName())));
                }
            }
        };
    }

    private static boolean isInsideApplicationVocabulary(JavaClass type) {
        JavaClass base = type.getBaseComponentType();
        String name = base.getName();
        return base.isPrimitive()
                || name.startsWith("java.")
                || name.contains(".application.")
                || name.contains(".domain.")
                || SHARED_API.matcher(name).matches();
    }

    private static ArchCondition<JavaClass> onlyDependOnOwnContextOrSharedApi() {
        return new ArchCondition<>("only depend on its own context, contracts and platform.starter") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String ownContext = contextOf(origin.getName());
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    String targetContext = contextOf(target.getName());
                    if (targetContext != null && !targetContext.equals(ownContext) && !isSharedApi(target)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> onlyDependOnOwnContextCommands() {
        return new ArchCondition<>("only depend on *Command classes from its own context") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String ownContext = contextOf(origin.getName());
                for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                    JavaClass target = dependency.getTargetClass();
                    if (!target.getSimpleName().endsWith("Command")
                            || DOCUMENTED_COMMAND_EXCEPTION.test(target)) {
                        continue;
                    }
                    String targetContext = contextOf(target.getName());
                    if (targetContext != null && !targetContext.equals(ownContext)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static String contextOf(String className) {
        Matcher matcher = CONTEXT.matcher(className);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static boolean isSharedApi(JavaClass target) {
        return SHARED_API.matcher(target.getName()).matches();
    }
}
