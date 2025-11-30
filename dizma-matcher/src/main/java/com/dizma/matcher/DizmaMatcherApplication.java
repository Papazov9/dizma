package com.dizma.matcher;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DizmaMatcherApplication {

    public static void main(String[] args) {
        SpringApplication.run(DizmaMatcherApplication.class, args);
    }
} 