package com.clinic.c46.clinical;

import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.clinical.contract.event.ResultAddedEvent;
import com.clinic.c46.platform.starter.config.CommonAxonConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.axonframework.serialization.SerializedObject;
import org.axonframework.serialization.Serializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class EventSerializationTest {

    private final ObjectMapper mapper = Jackson2ObjectMapperBuilder.json().build();
    private final Serializer serializer = new CommonAxonConfig().eventSerializer(mapper);

    @Test
    @DisplayName("A result event carrying free-form JSON data is stored under a stable type without class hints")
    void resultEventRoundTrips() throws Exception {
        JsonNode data = mapper.readTree("{\"height\":172,\"notes\":[\"ok\",\"fasting\"]}");
        var event = ResultAddedEvent.builder()
                .examinationId("exam-1")
                .doctorId("doc-1")
                .serviceId("svc-1")
                .data(data)
                .build();

        SerializedObject<byte[]> serialized = serializer.serialize(event, byte[].class);

        assertThat(serialized.getType().getName()).isEqualTo("result-added-v1");
        assertThat(new String(serialized.getData(), StandardCharsets.UTF_8)).doesNotContain("@class");
        assertThat((Object) serializer.deserialize(serialized)).isEqualTo(event);
    }
}
