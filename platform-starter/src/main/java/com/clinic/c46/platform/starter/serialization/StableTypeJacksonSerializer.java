package com.clinic.c46.platform.starter.serialization;

import org.axonframework.serialization.SerializedType;
import org.axonframework.serialization.SimpleSerializedType;
import org.axonframework.serialization.json.JacksonSerializer;

/**
 * {@link JacksonSerializer} that stores registered events under their stable type instead of the
 * class name. Anything not in the {@link EventTypeRegistry} keeps the default class-name behaviour,
 * which also lets an event stored under its class name still be read.
 */
public class StableTypeJacksonSerializer extends JacksonSerializer {

    private final EventTypeRegistry registry;

    public StableTypeJacksonSerializer(Builder builder, EventTypeRegistry registry) {
        super(builder);
        this.registry = registry;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public Class classForType(SerializedType type) {
        return registry.classOf(type.getName()).map(c -> (Class) c).orElseGet(() -> super.classForType(type));
    }

    @Override
    @SuppressWarnings("rawtypes")
    public SerializedType typeForClass(Class type) {
        SerializedType defaultType = super.typeForClass(type);
        return registry.typeOf(type)
                .<SerializedType>map(stableType -> new SimpleSerializedType(stableType, defaultType.getRevision()))
                .orElse(defaultType);
    }
}
