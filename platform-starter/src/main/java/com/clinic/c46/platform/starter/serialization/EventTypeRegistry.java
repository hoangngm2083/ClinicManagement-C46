package com.clinic.c46.platform.starter.serialization;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Explicit {@code stable type <-> event class} table, read from every
 * {@value #RESOURCE} on the classpath (each contract and service owns its own file).
 *
 * <p>The stable type is what lands in the event store, so renaming or moving an event class never
 * invalidates stored events. Types are never derived from class names for that reason.
 */
public final class EventTypeRegistry {

    public static final String RESOURCE = "META-INF/c46/event-types.properties";

    private final Map<String, Class<?>> classByType;
    private final Map<Class<?>, String> typeByClass;

    private EventTypeRegistry(Map<String, Class<?>> classByType, Map<Class<?>, String> typeByClass) {
        this.classByType = Collections.unmodifiableMap(classByType);
        this.typeByClass = Collections.unmodifiableMap(typeByClass);
    }

    /** @throws IllegalStateException on a missing class, a duplicated type or a class mapped twice */
    public static EventTypeRegistry load(ClassLoader classLoader) {
        Map<String, Class<?>> classByType = new HashMap<>();
        Map<Class<?>, String> typeByClass = new HashMap<>();
        try {
            Enumeration<URL> resources = classLoader.getResources(RESOURCE);
            while (resources.hasMoreElements()) {
                URL url = resources.nextElement();
                Properties properties = new Properties();
                try (InputStream in = url.openStream()) {
                    properties.load(in);
                }
                properties.forEach((type, className) -> register(classLoader, classByType, typeByClass,
                        type.toString().trim(), className.toString().trim(), url));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + RESOURCE, e);
        }
        return new EventTypeRegistry(classByType, typeByClass);
    }

    private static void register(ClassLoader classLoader, Map<String, Class<?>> classByType,
                                 Map<Class<?>, String> typeByClass, String type, String className, URL source) {
        Class<?> eventClass;
        try {
            eventClass = Class.forName(className, false, classLoader);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(
                    "Event type '" + type + "' in " + source + " maps to missing class " + className, e);
        }
        Class<?> previousClass = classByType.put(type, eventClass);
        if (previousClass != null && !previousClass.equals(eventClass)) {
            throw new IllegalStateException("Event type '" + type + "' is mapped to both "
                    + previousClass.getName() + " and " + className);
        }
        String previousType = typeByClass.put(eventClass, type);
        if (previousType != null && !previousType.equals(type)) {
            throw new IllegalStateException(className + " is mapped to both '" + previousType + "' and '" + type + "'");
        }
    }

    public Optional<String> typeOf(Class<?> eventClass) {
        return Optional.ofNullable(typeByClass.get(eventClass));
    }

    public Optional<Class<?>> classOf(String type) {
        return Optional.ofNullable(classByType.get(type));
    }

    public boolean isRegistered(Class<?> eventClass) {
        return typeByClass.containsKey(eventClass);
    }

    public int size() {
        return classByType.size();
    }
}
