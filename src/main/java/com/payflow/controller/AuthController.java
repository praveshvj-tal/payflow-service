package com.payflow.controller;

import com.payflow.dto.AuthDtos;
import com.payflow.exception.ApiException;
import com.payflow.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtService jwtService;

    private final String configuredUsername;
    private final String configuredPassword;

    public AuthController(JwtService jwtService,
                          @Value("${PAYFLOW_USERNAME:admin}") String configuredUsername,
                          @Value("${PAYFLOW_PASSWORD:admin}") String configuredPassword) {
        this.jwtService = jwtService;
        this.configuredUsername = configuredUsername;
        this.configuredPassword = configuredPassword;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.LoginResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        if (!configuredUsername.equals(request.username()) || !configuredPassword.equals(request.password())) {
            throw new ApiException("AUTH_INVALID_CREDENTIALS", "Invalid credentials", HttpStatus.UNAUTHORIZED);
        }

        String token = jwtService.generateToken(request.username());
        return ResponseEntity.ok(new AuthDtos.LoginResponse("Bearer", token, jwtService.expiresInSeconds()));
    }
}

