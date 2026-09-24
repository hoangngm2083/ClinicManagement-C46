package com.clinic.c46.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.platform.starter.serialization.EventCatalogCheck;
import com.clinic.c46.platform.starter.serialization.EventTypeRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventCatalogTest {

    @Test
    @DisplayName("Every identity event, including its contract events, has a stable event type")
    void everyEventHasAStableType() {
        EventTypeRegistry registry = EventTypeRegistry.load(getClass().getClassLoader());

        assertThat(EventCatalogCheck.unregisteredEvents(registry, "com.clinic.c46.organization")).isEmpty();
    }
}
