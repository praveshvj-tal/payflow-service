package com.payflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payflow")
public record PayflowProperties(Security security, AuthorizeNet authorizeNet) {

    public record Security(Jwt jwt) {
        public record Jwt(String secret, String issuer, long expiresSeconds) {
        }
    }

    public record AuthorizeNet(String apiLoginId, String transactionKey, String environment) {
    }
}

