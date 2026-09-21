package com.clinic.c46.platform.starter.serialization;

import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.platform.starter.config.CommonAxonConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.util.Properties;
import org.axonframework.serialization.AnnotationRevisionResolver;
import org.axonframework.serialization.RevisionResolver;
import org.axonframework.serialization.Serializer;
import org.axonframework.springboot.EventProcessorProperties;
import org.axonframework.springboot.SerializerProperties;
import org.axonframework.springboot.TagsConfigurationProperties;
import org.axonframework.springboot.autoconfig.AxonAutoConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.context.support.GenericApplicationContext;

/**
 * Axon builds its own serializer for events/messages when {@code axon.serializer.events} is a concrete type
 * ({@code jackson}), which silently bypasses the beans in {@code CommonAxonConfig}. This pins the shared properties
 * to the value that defers to those beans.
 */
class AxonSerializerWiringTest {

    @Test
    @DisplayName("Events and messages never get a serializer Axon builds itself from the shared properties")
    void eventsAndMessagesReuseTheGeneralSerializer() throws Exception {
        Properties common = new Properties();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("application-common.properties")) {
            common.load(in);
        }
        SerializerProperties serializerProperties = new Binder(new MapConfigurationPropertySource(common))
                .bind("axon.serializer", SerializerProperties.class)
                .get();
        AxonAutoConfiguration axon = new AxonAutoConfiguration(new EventProcessorProperties(),
                serializerProperties, new TagsConfigurationProperties(), new GenericApplicationContext());
        RevisionResolver revisionResolver = new AnnotationRevisionResolver();
        Serializer general = new CommonAxonConfig().serializer(new ObjectMapper());

        Serializer messages = axon.messageSerializer(general, revisionResolver);
        Serializer events = axon.eventSerializer(general, messages, revisionResolver);

        assertThat(general).isNotInstanceOf(StableTypeJacksonSerializer.class);
        assertThat(messages).isSameAs(general);
        assertThat(events).isSameAs(general);
    }
}
