package com.payflow.security;

import com.payflow.config.PayflowProperties;
import com.payflow.exception.ApiException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private static final int MIN_HS256_KEY_BYTES = 32; // 256 bits

    private final PayflowProperties properties;
    private final SecretKey secretKey;

    public JwtService(PayflowProperties properties) {
        this.properties = properties;

        String secret = properties.security().jwt().secret();
        if (secret == null || secret.isBlank()) {
            throw new ApiException("JWT_SECRET_MISSING", "JWT secret is missing. Set env var JWT_SECRET.", HttpStatus.INTERNAL_SERVER_ERROR);
        }

        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_HS256_KEY_BYTES) {
            throw new ApiException(
                    "JWT_SECRET_TOO_SHORT",
                    "JWT secret is too short for HS256. It must be at least 32 bytes (256 bits).",
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }

        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(String subject) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(properties.security().jwt().expiresSeconds());
        return Jwts.builder()
                .issuer(properties.security().jwt().issuer())
                .subject(subject)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(secretKey)
                .compact();
    }

    public Claims parseAndValidate(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .requireIssuer(properties.security().jwt().issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long expiresInSeconds() {
        return properties.security().jwt().expiresSeconds();
    }
}
