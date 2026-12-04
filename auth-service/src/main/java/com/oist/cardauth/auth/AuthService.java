package com.oist.cardauth.auth;

import com.oist.cardauth.common.ApiException;
import com.oist.cardauth.common.StageTimer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AppUserRepository repository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthDtos.RegisterResponse register(AuthDtos.RegisterRequest request) {
        if (repository.existsByUsername(request.username())) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Username already exists");
        }
        String hash = StageTimer.time("bcrypt-hash", () -> passwordEncoder.encode(request.password()));
        AppUser user = repository.save(AppUser.builder()
                .username(request.username())
                .passwordHash(hash)
                .role("MERCHANT")
                .createdAt(Instant.now())
                .build());
        log.info("Registered user {}", user.getUsername());
        return new AuthDtos.RegisterResponse(user.getId(), user.getUsername(), user.getRole());
    }

    @Transactional(readOnly = true)
    public AuthDtos.TokenResponse login(AuthDtos.LoginRequest request) {
        AppUser user = StageTimer.time("db-find-user", () -> repository.findByUsername(request.username()))
                .orElseThrow(AuthService::invalidCredentials);
        boolean matches = StageTimer.time("bcrypt-verify", () -> passwordEncoder.matches(request.password(), user.getPasswordHash()));
        if (!matches) {
            throw invalidCredentials();
        }
        String token = StageTimer.time("jwt-sign", () -> jwtService.generate(user));
        log.info("Login success for {}", user.getUsername());
        return new AuthDtos.TokenResponse(token, "Bearer", jwtService.getExpirationSeconds(), user.getUsername());
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid username or password");
    }
}
