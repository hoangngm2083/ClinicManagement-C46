package com.clinic.c46.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.TreeSet;
import org.axonframework.modelling.command.AggregateRoot;
import org.axonframework.spring.stereotype.Aggregate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

class AggregateTypeTest {

    private static final Set<String> PINNED_TYPES = Set.of("AppointmentAggregate", "SlotAggregate", "InvoiceAggregate", "TransactionAggregate", "BulkStatusAggregate", "MedicalPackageAggregate", "MedicalServiceAggregate", "PatientAggregate");

    @Test
    @DisplayName("Aggregate types stored with events stay pinned and every aggregate declares its type explicitly")
    void aggregateTypesArePinned() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Aggregate.class));
        Set<String> types = new TreeSet<>();

        for (var bean : scanner.findCandidateComponents("com.clinic.c46.booking")) {
            Class<?> aggregate = Class.forName(bean.getBeanClassName());
            AggregateRoot root = aggregate.getAnnotation(AggregateRoot.class);
            assertThat(root)
                    .as("%s must carry @AggregateRoot(type = ...)", aggregate.getSimpleName())
                    .isNotNull();
            types.add(root.type());
        }

        assertThat(types).isEqualTo(new TreeSet<>(PINNED_TYPES));
    }
}
