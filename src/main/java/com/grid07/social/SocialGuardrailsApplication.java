package com.grid07.social;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SocialGuardrailsApplication {
    public static void main(String[] args) {
        SpringApplication.run(SocialGuardrailsApplication.class, args);
    }
}
