package com.clinic.c46.platform.starter.config;

import com.clinic.c46.platform.starter.serialization.EventTypeRegistry;
import com.clinic.c46.platform.starter.serialization.StableTypeJacksonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.axonframework.serialization.Serializer;
import org.axonframework.serialization.json.JacksonSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.PropertySource;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@PropertySource("classpath:application-common.properties")
@EnableScheduling
public class CommonAxonConfig {

    /**
     * Serializer for sagas, deadlines and every command/query message (also used for {@code axon.serializer.messages=default}).
     * Default typing stays on: a handler returning {@code Optional<T>}/{@code List<T>} loses its element type
     * over JSON, and without {@code @class} the caller receives a {@code LinkedHashMap}.
     */
    @Bean
    @Primary
    public Serializer serializer(ObjectMapper objectMapper) {
        return JacksonSerializer.builder()
                .objectMapper(objectMapper.copy())
                .classLoader(classLoader())
                .defaultTyping()
                .lenientDeserialization()
                .build();
    }

    /**
     * Events are persisted, so they get their own serializer: stable event types and no {@code @class}, which
     * lets an event class be renamed or moved without invalidating stored events.
     */
    @Bean
    public Serializer eventSerializer(ObjectMapper objectMapper) {
        ClassLoader classLoader = classLoader();
        JacksonSerializer.Builder builder = JacksonSerializer.builder()
                .objectMapper(objectMapper.copy())
                .classLoader(classLoader)
                .lenientDeserialization();
        return new StableTypeJacksonSerializer(builder, EventTypeRegistry.load(classLoader));
    }

    private static ClassLoader classLoader() {
        ClassLoader contextClassLoader = Thread.currentThread().getContextClassLoader();
        return contextClassLoader != null ? contextClassLoader : CommonAxonConfig.class.getClassLoader();
    }

    // DeadlineManager -> DeadlineManagerConfig; error handler + DLQ -> EventProcessorErrorHandlingConfig.
}
