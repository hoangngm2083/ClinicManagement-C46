package com.clinic.c46.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.booking.contract.event.MedicalPackageCreatedEvent;
import com.clinic.c46.booking.contract.event.MedicalServiceCreatedEvent;
import com.clinic.c46.platform.starter.config.CommonAxonConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.axonframework.serialization.SerializedObject;
import org.axonframework.serialization.Serializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class EventSerializationTest {

    private final ObjectMapper mapper = Jackson2ObjectMapperBuilder.json().build();
    private final Serializer serializer = new CommonAxonConfig().eventSerializer(mapper);

    @Test
    @DisplayName("A package event with a set of service ids is stored under a stable type without class hints")
    void packageEventRoundTrips() {
        var event = MedicalPackageCreatedEvent.builder()
                .medicalPackageId("mp-1")
                .name("Kham tong quat")
                .description("Goi co ban")
                .price(new BigDecimal("500000.00"))
                .serviceIds(Set.of("s-1", "s-2"))
                .image("img.png")
                .priceVersion(1)
                .build();

        SerializedObject<byte[]> serialized = serializer.serialize(event, byte[].class);

        assertThat(serialized.getType().getName()).isEqualTo("medical-package-created-v1");
        assertThat(new String(serialized.getData(), StandardCharsets.UTF_8)).doesNotContain("@class");
        assertThat((Object) serializer.deserialize(serialized)).isEqualTo(event);
    }

    @Test
    @DisplayName("A service event carrying a form template JsonNode round-trips")
    void serviceEventWithJsonNodeRoundTrips() throws Exception {
        JsonNode form = mapper.readTree("{\"components\":[{\"key\":\"weight\",\"type\":\"number\"}]}");
        var event = MedicalServiceCreatedEvent.builder()
                .medicalServiceId("ms-1")
                .name("Xet nghiem mau")
                .description("Sinh hoa")
                .processingPriority(2)
                .departmentId("dep-1")
                .formTemplate(form)
                .build();

        SerializedObject<byte[]> serialized = serializer.serialize(event, byte[].class);

        assertThat(serialized.getType().getName()).isEqualTo("medical-service-created-v1");
        assertThat(new String(serialized.getData(), StandardCharsets.UTF_8)).doesNotContain("@class");
        assertThat((Object) serializer.deserialize(serialized)).isEqualTo(event);
    }
}
