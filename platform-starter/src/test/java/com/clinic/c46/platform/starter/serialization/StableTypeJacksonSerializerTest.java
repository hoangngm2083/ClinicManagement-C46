package com.clinic.c46.platform.starter.serialization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.axonframework.serialization.SerializedObject;
import org.axonframework.serialization.SimpleSerializedObject;
import org.axonframework.serialization.SimpleSerializedType;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StableTypeJacksonSerializerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final EventTypeRegistry registry = EventTypeRegistry.load(getClass().getClassLoader());
    private final StableTypeJacksonSerializer serializer = new StableTypeJacksonSerializer(
            JacksonSerializer.builder().objectMapper(MAPPER.copy()).lenientDeserialization(), registry);

    private SampleCreatedEvent sample() throws Exception {
        JsonNode form = MAPPER.readTree("{\"fields\":[{\"name\":\"height\"}]}");
        return new SampleCreatedEvent("e-1", Set.of("s-1", "s-2"), form,
                new SampleCreatedEvent.Price(2, new BigDecimal("150000.00")));
    }

    @Test
    @DisplayName("A registered event is stored under its stable type, not its class name")
    void registeredEventUsesStableType() throws Exception {
        SerializedObject<byte[]> serialized = serializer.serialize(sample(), byte[].class);

        assertThat(serialized.getType().getName()).isEqualTo("sample-created-v1");
    }

    @Test
    @DisplayName("The payload carries no class hint and round-trips to an equal event")
    void payloadHasNoClassHintAndRoundTrips() throws Exception {
        SampleCreatedEvent original = sample();

        SerializedObject<byte[]> serialized = serializer.serialize(original, byte[].class);
        SampleCreatedEvent restored = serializer.deserialize(serialized);

        assertThat(new String(serialized.getData(), StandardCharsets.UTF_8)).doesNotContain("@class");
        assertThat(restored).isEqualTo(original);
    }

    @Test
    @DisplayName("An event stored under its class name can still be read")
    void classNameStillResolves() throws Exception {
        SampleCreatedEvent original = sample();
        byte[] json = MAPPER.writeValueAsBytes(original);
        var classNameType = new SimpleSerializedType(SampleCreatedEvent.class.getName(), null);

        Object restored = serializer.deserialize(new SimpleSerializedObject<>(json, byte[].class, classNameType));

        assertThat(restored).isEqualTo(original);
    }

    @Test
    @DisplayName("An event that is not registered keeps its class name as type")
    void unregisteredEventKeepsClassName() {
        SerializedObject<byte[]> serialized = serializer.serialize(new UnregisteredEvent("x"), byte[].class);

        assertThat(serialized.getType().getName()).isEqualTo(UnregisteredEvent.class.getName());
        assertThat((Object) serializer.deserialize(serialized)).isEqualTo(new UnregisteredEvent("x"));
    }

    @Test
    @DisplayName("Registry loading fails fast when a type points to a missing class")
    void missingClassFailsFast(@TempDir Path dir) throws Exception {
        try (URLClassLoader loader = loaderWith(dir, "ghost-v1=com.example.DoesNotExist\n")) {
            assertThatThrownBy(() -> EventTypeRegistry.load(loader))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("ghost-v1");
        }
    }

    @Test
    @DisplayName("Registry loading fails fast when one type is declared for two classes")
    void duplicateTypeFailsFast(@TempDir Path dir) throws Exception {
        try (URLClassLoader loader = loaderWith(dir, "sample-created-v1=" + UnregisteredEvent.class.getName() + "\n")) {
            assertThatThrownBy(() -> EventTypeRegistry.load(loader))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("sample-created-v1");
        }
    }

    @Test
    @DisplayName("Registry reads every type declared in the classpath resources")
    void registryReadsClasspathResources() {
        assertThat(registry.size()).isEqualTo(1);
        assertThat(registry.isRegistered(SampleCreatedEvent.class)).isTrue();
    }

    private URLClassLoader loaderWith(Path dir, String content) throws Exception {
        Path resource = dir.resolve(EventTypeRegistry.RESOURCE);
        Files.createDirectories(resource.getParent());
        Files.writeString(resource, content);
        return new URLClassLoader(new URL[] {dir.toUri().toURL()}, getClass().getClassLoader());
    }
}
