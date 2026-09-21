package com.clinic.c46.identity.staff.domain.aggregate;

import com.clinic.c46.identity.staff.domain.command.CreateStaffCommand;
import com.clinic.c46.identity.staff.domain.enums.Role;
import com.clinic.c46.identity.staff.domain.event.StaffCreatedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * No secret may enter the event store.
 *
 * <p>The event store is append-only and replayed, so a plaintext password there can never be
 * removed or rotated. This checks the event shape so the field cannot be reintroduced.
 */
class StaffCreatedEventSecrecyTest {

    /** Ten truong bi coi la bi mat, khong duoc phep ton tai trong event. */
    private static final List<String> SECRET_FIELD_NAMES =
            List.of("password", "passwd", "pwd", "secret", "credential", "token", "apikey");

    @Test
    @DisplayName("C8: StaffCreatedEvent must contain NO secret field")
    void staffCreatedEventCarriesNoSecret() {
        List<String> offending = Arrays.stream(StaffCreatedEvent.class.getRecordComponents())
                .map(RecordComponent::getName)
                .filter(StaffCreatedEventSecrecyTest::looksSecret)
                .toList();

        assertThat(offending)
                .as("the event store is immutable - a password in there can never be removed")
                .isEmpty();
    }

    @Test
    @DisplayName("C8: CreateStaffCommand carries no password either (keeps it out of the event)")
    void createStaffCommandCarriesNoSecret() {
        List<String> offending = Arrays.stream(CreateStaffCommand.class.getRecordComponents())
                .map(RecordComponent::getName)
                .filter(StaffCreatedEventSecrecyTest::looksSecret)
                .toList();

        assertThat(offending).isEmpty();
    }

    @Test
    @DisplayName("The event still carries the business data the read model needs")
    void staffCreatedEventStillCarriesTheBusinessData() {
        List<String> names = Arrays.stream(StaffCreatedEvent.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();

        assertThat(names).contains("staffId", "name", "email", "phone", "role", "departmentId");
    }

    @Test
    @DisplayName("StaffAggregate still creates a staff member without a password in the command")
    void aggregateStillWorksWithoutPassword() {
        org.axonframework.test.aggregate.AggregateTestFixture<StaffAggregate> fixture =
                new org.axonframework.test.aggregate.AggregateTestFixture<>(StaffAggregate.class);

        fixture.givenNoPriorActivity()
                .when(new CreateStaffCommand("staff-1", "Nguyen Van A", "a@example.com", "0900000000",
                        "Bac si noi tong quat", null, Role.findByCode(0), "chu-ky",
                        "dept-1", "bsa"))
                .expectSuccessfulHandlerExecution();
    }

    private static boolean looksSecret(String fieldName) {
        String normalised = fieldName.toLowerCase(Locale.ROOT).replace("_", "");
        return SECRET_FIELD_NAMES.stream().anyMatch(normalised::contains);
    }
}
