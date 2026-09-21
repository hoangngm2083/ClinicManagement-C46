package com.clinic.c46.platform.starter.serialization;

import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.platform.starter.config.CommonAxonConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.axonframework.serialization.SerializedObject;
import org.axonframework.serialization.Serializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class CommonAxonConfigSerializersTest {

    private final CommonAxonConfig config = new CommonAxonConfig();
    private final ObjectMapper mapper = Jackson2ObjectMapperBuilder.json().build();

    @Test
    @DisplayName("The message serializer keeps the element type of an Optional so a query caller gets its DTO back")
    void optionalQueryResponseKeepsItsType() {
        Serializer messages = config.serializer(mapper);

        SerializedObject<byte[]> serialized = messages.serialize(Optional.of(new UnregisteredEvent("x")), byte[].class);
        Object restored = messages.deserialize(serialized);

        assertThat(restored).isInstanceOf(Optional.class);
        assertThat(((Optional<?>) restored).orElseThrow()).isEqualTo(new UnregisteredEvent("x"));
    }

    @Test
    @DisplayName("The message serializer keeps the element type of a List")
    void listQueryResponseKeepsItsType() {
        Serializer messages = config.serializer(mapper);

        SerializedObject<byte[]> serialized = messages.serialize(List.of(new UnregisteredEvent("x")), byte[].class);
        List<Object> restored = messages.deserialize(serialized);

        assertThat(restored).containsExactly(new UnregisteredEvent("x"));
    }

    @Test
    @DisplayName("The event serializer writes no class hints so stored events do not depend on class names")
    void eventPayloadHasNoClassHint() {
        Serializer events = config.eventSerializer(mapper);

        SerializedObject<byte[]> serialized = events.serialize(new UnregisteredEvent("x"), byte[].class);

        assertThat(new String(serialized.getData(), StandardCharsets.UTF_8)).doesNotContain("@class");
    }
}
