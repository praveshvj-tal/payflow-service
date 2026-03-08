package com.payflow.security;

import com.payflow.config.PayflowProperties;
import com.payflow.exception.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    @Test
    void generateAndParse() {
        PayflowProperties props = new PayflowProperties(
                new PayflowProperties.Security(new PayflowProperties.Security.Jwt("test-secret-test-secret-test-secret-test-secret", "payflow-service", 60)),
                new PayflowProperties.AuthorizeNet("x", "y", "sandbox")
        );

        JwtService service = new JwtService(props);
        String token = service.generateToken("user1");
        assertNotNull(token);

        var claims = service.parseAndValidate(token);
        assertEquals("user1", claims.getSubject());
        assertEquals("payflow-service", claims.getIssuer());
        assertEquals(60, service.expiresInSeconds());
    }

    @Test
    void constructor_throwsWhenSecretMissing() {
        PayflowProperties props = new PayflowProperties(
                new PayflowProperties.Security(new PayflowProperties.Security.Jwt("", "payflow-service", 60)),
                new PayflowProperties.AuthorizeNet("x", "y", "sandbox")
        );

        ApiException ex = assertThrows(ApiException.class, () -> new JwtService(props));
        assertEquals("JWT_SECRET_MISSING", ex.getCode());
        assertEquals(500, ex.getStatus().value());
    }

    @Test
    void constructor_throwsWhenSecretTooShort() {
        PayflowProperties props = new PayflowProperties(
                new PayflowProperties.Security(new PayflowProperties.Security.Jwt("short-secret", "payflow-service", 60)),
                new PayflowProperties.AuthorizeNet("x", "y", "sandbox")
        );

        ApiException ex = assertThrows(ApiException.class, () -> new JwtService(props));
        assertEquals("JWT_SECRET_TOO_SHORT", ex.getCode());
        assertEquals(500, ex.getStatus().value());
    }

    @Test
    void parseAndValidate_throwsWhenIssuerDoesNotMatch() {
        PayflowProperties props = new PayflowProperties(
                new PayflowProperties.Security(new PayflowProperties.Security.Jwt("test-secret-test-secret-test-secret-test-secret", "issuer-1", 60)),
                new PayflowProperties.AuthorizeNet("x", "y", "sandbox")
        );

        JwtService service = new JwtService(props);

        // token with different issuer
        PayflowProperties props2 = new PayflowProperties(
                new PayflowProperties.Security(new PayflowProperties.Security.Jwt("test-secret-test-secret-test-secret-test-secret", "issuer-2", 60)),
                new PayflowProperties.AuthorizeNet("x", "y", "sandbox")
        );
        String token = new JwtService(props2).generateToken("user1");

        assertThrows(io.jsonwebtoken.JwtException.class, () -> service.parseAndValidate(token));
    }
}
