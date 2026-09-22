package com.clinic.c46.clinical.examination.application.service.examination;

import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ExamView;
import com.clinic.c46.platform.starter.security.CallerContext;
import com.clinic.c46.platform.starter.security.JwtTokenVerifier.AuthenticatedUser;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Row-level visibility of examinations.
 *
 * <p>The tests build the predicate against a mocked Criteria API and assert which branch was taken;
 * what SQL it turns into is the database's business. The {@code @PreAuthorize} on the read service
 * is a separate mechanism and is not exercised here — a plain unit test has no proxy.
 */
@SuppressWarnings("unchecked")
class ExamVisibilityPolicyTest {

    private final CallerContext callerContext = mock(CallerContext.class);
    private final ExamVisibilityPolicy policy = new ExamVisibilityPolicy(callerContext);

    private final Root<ExamView> root = mock(Root.class, RETURNS_DEEP_STUBS);
    private final CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
    private final CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

    private void callerIs(String staffId, String role) {
        when(callerContext.require()).thenReturn(new AuthenticatedUser("someone", "1", staffId, role));
    }

    private void buildPredicate() {
        policy.visibleToCaller()
                .toPredicate(root, query, cb);
    }

    @Test
    @DisplayName("Another service asking on its own behalf sees every examination")
    void systemCallerSeesEverything() {
        when(callerContext.isSystem()).thenReturn(true);

        buildPredicate();

        verify(cb).conjunction();
        verify(callerContext, never()).require();
    }

    @Test
    @DisplayName("An admin sees every examination")
    void adminSeesEverything() {
        callerIs(null, "ADMIN");

        buildPredicate();

        verify(cb).conjunction();
    }

    @Test
    @DisplayName("A manager sees every examination")
    void managerSeesEverything() {
        callerIs("staff-2", "MANAGER");

        buildPredicate();

        verify(cb).conjunction();
    }

    @Test
    @DisplayName("A doctor sees only the examinations they wrote a result on")
    void doctorSeesOnlyTheirOwn() {
        callerIs("staff-1", "DOCTOR");

        buildPredicate();

        verify(cb).equal(anyExpression(), eq((Object) "staff-1"));
        verify(root).get("id");
        verify(cb, never()).conjunction();
        verify(cb, never()).disjunction();
    }

    @Test
    @DisplayName("A receptionist sees only the examinations they opened")
    void receptionistSeesOnlyTheirOwn() {
        callerIs("staff-3", "RECEPTIONIST");

        buildPredicate();

        verify(root).get("createdByStaffId");
        verify(cb).equal(anyExpression(), eq((Object) "staff-3"));
        verify(cb, never()).conjunction();
        verify(cb, never()).disjunction();
    }

    @Test
    @DisplayName("A receptionist with no staff id sees nothing rather than every examination")
    void receptionistWithoutStaffIdSeesNothing() {
        callerIs(null, "RECEPTIONIST");

        buildPredicate();

        verify(cb).disjunction();
    }

    @Test
    @DisplayName("A token whose role claim is missing or unknown grants nothing rather than everything")
    void unknownRoleSeesNothing() {
        callerIs("staff-4", null);

        buildPredicate();

        verify(cb).disjunction();
    }

    @Test
    @DisplayName("A doctor with no staff id sees nothing rather than every examination")
    void doctorWithoutStaffIdSeesNothing() {
        callerIs(null, "DOCTOR");

        buildPredicate();

        verify(cb).disjunction();
    }

    @Test
    @DisplayName("A request carrying no identity is rejected instead of answered with an empty page")
    void anonymousCallerIsRejected() {
        when(callerContext.require()).thenThrow(new AuthenticationCredentialsNotFoundException("no caller"));

        assertThatThrownBy(policy::visibleToCaller).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    /** Picks the {@code equal(Expression, Object)} overload without an ambiguous {@code any()}. */
    private static Expression<String> anyExpression() {
        return org.mockito.ArgumentMatchers.any();
    }
}
