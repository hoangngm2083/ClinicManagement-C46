package com.clinic.c46.booking.billing.application.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.clinic.c46.booking.catalog.application.port.in.PackageLookup;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PackageSnapshotsTest {

    @Test
    @DisplayName("An unknown package fails the snapshot instead of issuing a cheaper invoice")
    void failsOnUnknownPackage() {
        PackageLookup lookup = mock(PackageLookup.class);
        when(lookup.findAllByIds(Set.of("pkg-1"))).thenReturn(List.of());

        assertThatThrownBy(() -> new PackageSnapshots(lookup).of(Set.of("pkg-1")))
                .isInstanceOf(IllegalStateException.class);
    }
}
