package com.oist.cardauth.auth;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;

@Slf4j
@Configuration
public class AuthConfig {

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CommandLineRunner seedMerchant(AppUserRepository repository, BCryptPasswordEncoder encoder) {
        return args -> {
            if (!repository.existsByUsername("merchant1")) {
                repository.save(AppUser.builder()
                        .username("merchant1")
                        .passwordHash(encoder.encode("pass123"))
                        .role("MERCHANT")
                        .createdAt(Instant.now())
                        .build());
                log.info("Seeded user merchant1 / pass123");
            }
        };
    }
}
