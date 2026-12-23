package com.ramazan.keepup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class KeepUpApplication {

    public static void main(String[] args) {
        SpringApplication.run(KeepUpApplication.class, args);
    }

}
