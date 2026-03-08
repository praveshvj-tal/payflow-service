package com.payflow.controller;

import com.payflow.config.PayflowProperties;
import com.payflow.security.JwtService;
import com.payflow.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@Import({AuthControllerTest.TestConfig.class, SecurityConfig.class})
class AuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @TestConfiguration
    static class TestConfig {
        @Bean
        JwtService jwtService() {
            PayflowProperties props = new PayflowProperties(
                    new PayflowProperties.Security(new PayflowProperties.Security.Jwt("test-secret-test-secret-test-secret-test-secret", "payflow-service", 60)),
                    new PayflowProperties.AuthorizeNet("x", "y", "sandbox")
            );
            return new JwtService(props);
        }
    }

    @Test
    void login_unauthorized_whenBadCredentials() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"bad\",\"password\":\"bad\"}"))
                .andExpect(status().isUnauthorized());
    }
}
