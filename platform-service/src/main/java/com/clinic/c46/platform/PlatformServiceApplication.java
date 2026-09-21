package com.clinic.c46.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Scans only the two business packages: this application sits above {@code platform.starter} and
 * {@code platform.contract}, which must not be picked up by component scanning.
 */
@SpringBootApplication(scanBasePackages = {"com.clinic.c46.platform.notification", "com.clinic.c46.platform.file"})
public class PlatformServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlatformServiceApplication.class, args);
    }

}
