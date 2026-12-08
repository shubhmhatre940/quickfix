package com.quickfix;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan("com.quickfix")
public class QuickFixApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuickFixApplication.class, args);
    }
}
