package com.clinic.c46.platform.starter.serialization;

import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;

/**
 * Regression check for a module's own test suite: finds event classes that were added without a stable
 * type in {@value EventTypeRegistry#RESOURCE}, which would silently be stored under their class name.
 */
public final class EventCatalogCheck {

    private EventCatalogCheck() {
    }

    /** Event classes = simple name ending in {@code Event}, living in a package segment named {@code event}. */
    public static List<String> unregisteredEvents(EventTypeRegistry registry, String basePackage) {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter((reader, factory) -> {
            String name = reader.getClassMetadata().getClassName();
            return name.endsWith("Event") && name.contains(".event.");
        });
        List<String> missing = new ArrayList<>();
        scanner.findCandidateComponents(basePackage).forEach(bean -> {
            String className = bean.getBeanClassName();
            try {
                Class<?> type = Class.forName(className, false, Thread.currentThread().getContextClassLoader());
                if (!registry.isRegistered(type)) {
                    missing.add(className);
                }
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        });
        return missing;
    }
}
