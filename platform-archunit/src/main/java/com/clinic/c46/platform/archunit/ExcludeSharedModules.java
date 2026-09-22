package com.clinic.c46.platform.archunit;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;
import java.util.regex.Pattern;

/**
 * Keeps the contract modules and {@code platform-starter} out of a service's analysis. They share the
 * {@code com.clinic.c46.<context>} prefix with the service, and Maven puts them on the classpath as directories in a
 * reactor build but as jars otherwise, so {@code DoNotIncludeJars} alone would make the imported classes, and with
 * them the frozen violations, depend on how the build was started.
 */
public final class ExcludeSharedModules implements ImportOption {

    private static final Pattern SHARED = Pattern.compile(".*/com/clinic/c46/(?:[^/]+/contract|platform/starter)/.*");

    @Override
    public boolean includes(Location location) {
        return !location.matches(SHARED);
    }
}
