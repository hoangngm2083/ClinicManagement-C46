package com.clinic.c46.clinical.examination.application.service.examination;

import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ExamView;
import com.clinic.c46.organization.contract.enums.Role;
import com.clinic.c46.platform.starter.security.CallerContext;
import com.clinic.c46.platform.starter.security.JwtTokenVerifier.AuthenticatedUser;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Which examinations the current caller may read.
 *
 * <p>A doctor sees the examinations they wrote a result on, a receptionist the ones they opened, an
 * admin or a manager everything. The role comes from the token claim, whose vocabulary identity
 * publishes in {@link Role} — clinical never asks identity at read time, because a permission check
 * must not turn a list endpoint into one call per row to another service.
 *
 * <p>Both personal rules read a field the examination already carries, so widening one later (a
 * receptionist following the patients they look after, say) is a change of predicate here and
 * nothing else.
 */
@Component
@RequiredArgsConstructor
public class ExamVisibilityPolicy {

    private final CallerContext callerContext;

    public Specification<ExamView> visibleToCaller() {
        if (callerContext.isSystem()) {
            // No person to narrow by: another service asking on its own behalf, already vouched for by the bus.
            return everything();
        }

        AuthenticatedUser caller = callerContext.require();
        Optional<Role> role = Role.findByName(caller.role());

        if (role.isEmpty()) {
            // Fail closed: a token we cannot place carries no authority at all.
            return nothing();
        }

        String staffId = caller.staffId();
        if (staffId == null) {
            // A personal rule needs a person; only the clinic-wide roles work without one.
            return role.get() == Role.ADMIN || role.get() == Role.MANAGER ? everything() : nothing();
        }

        return switch (role.get()) {
            case ADMIN, MANAGER -> everything();
            case DOCTOR -> authoredBy(staffId);
            case RECEPTIONIST -> openedBy(staffId);
        };
    }

    /** Examinations whose medical form this receptionist opened. */
    private Specification<ExamView> openedBy(String receptionistId) {
        return (root, query, cb) -> cb.equal(root.get("createdByStaffId"), receptionistId);
    }

    /**
     * Examinations carrying a result by this doctor, expressed as {@code id IN (subquery)} rather
     * than a join on the results collection: a join would count an examination once per matching
     * result and inflate the page total.
     */
    private Specification<ExamView> authoredBy(String doctorId) {
        return (root, query, cb) -> {
            Subquery<String> authored = query.subquery(String.class);
            Root<ExamView> exam = authored.from(ExamView.class);
            Join<Object, Object> results = exam.join("results");

            authored.select(exam.get("id"))
                    .where(cb.equal(results.get("doctorId"), doctorId));

            return root.get("id")
                    .in(authored);
        };
    }

    private Specification<ExamView> everything() {
        return (root, query, cb) -> cb.conjunction();
    }

    private Specification<ExamView> nothing() {
        return (root, query, cb) -> cb.disjunction();
    }
}
