package com.safetynet.migration;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class MigrationSafetyNetApplication {
    public static void main(String[] args) {
        SpringApplication.run(MigrationSafetyNetApplication.class, args);
    }
}
