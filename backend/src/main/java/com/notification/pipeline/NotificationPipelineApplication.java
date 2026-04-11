package com.notification.pipeline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class NotificationPipelineApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationPipelineApplication.class, args);
    }
}
