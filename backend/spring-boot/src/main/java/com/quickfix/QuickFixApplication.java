package com.quickfix;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan("com.quickfix")
public class QuickFixApplication {

    static {
        // Keep JVM default timezone aligned with hibernate.jdbc.time_zone=UTC so PostgreSQL TIME
        // columns (such as operating_start_local) round-trip losslessly regardless of host OS
        // timezone. Business timezones (e.g. Asia/Kolkata) are always evaluated explicitly.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    public static void main(String[] args) {
        SpringApplication.run(QuickFixApplication.class, args);
    }
}
