package com.clinic.c46.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class RouteConsistencyTest {

    private static final String PREFIX = "spring.cloud.gateway.server.webflux.routes[";
    private static final Pattern ROUTE_KEY = Pattern.compile(Pattern.quote(PREFIX) + "([0-9]+)" + Pattern.quote("].")
            + "(id|" + Pattern.quote("predicates[0]") + "|" + Pattern.quote("filters[0]") + ")");

    /** index -> "id | predicate | filter", so hosts (which differ per profile) are ignored. */
    private Map<Integer, String> routes(String file) throws IOException {
        Properties props = new Properties();
        try (InputStream in = new ClassPathResource(file).getInputStream()) {
            props.load(in);
        }
        Map<Integer, String[]> parts = new TreeMap<>();
        props.forEach((k, v) -> {
            var m = ROUTE_KEY.matcher(k.toString());
            if (m.matches()) {
                int slot = switch (m.group(2)) {
                    case "id" -> 0;
                    case "predicates[0]" -> 1;
                    default -> 2;
                };
                parts.computeIfAbsent(Integer.parseInt(m.group(1)), i -> new String[3])[slot] = v.toString();
            }
        });
        Map<Integer, String> result = new TreeMap<>();
        parts.forEach((i, p) -> result.put(i, String.join(" | ", p)));
        return result;
    }

    @Test
    @DisplayName("All three gateway profiles declare the same contiguous routes")
    void profilesDeclareTheSameRoutes() throws IOException {
        Map<Integer, String> base = routes("application.properties");

        assertThat(base.keySet()).containsExactly(0, 1, 2, 3, 4);
        assertThat(routes("application-docker.properties")).isEqualTo(base);
        assertThat(routes("application-local.properties")).isEqualTo(base);
    }
}
