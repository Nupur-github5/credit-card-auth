package com.oist.cardauth.card;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = "com.oist.cardauth")
@EnableFeignClients(basePackages = "com.oist.cardauth")
public class CardValidationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CardValidationServiceApplication.class, args);
    }
}
