package com.didauvivu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class DiDauViVuApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiDauViVuApplication.class, args);
    }
}
