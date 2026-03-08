package com.payflow.controller;

import com.payflow.config.PayflowProperties;
import com.payflow.dto.PaymentDtos;
import com.payflow.security.JwtService;
import com.payflow.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
class PaymentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    PaymentService paymentService;

    @TestConfiguration
    static class JwtTestConfig {
        @Bean
        JwtService jwtService() {
            PayflowProperties props = new PayflowProperties(
                    new PayflowProperties.Security(
                            new PayflowProperties.Security.Jwt(
                                    "test-secret-test-secret-test-secret-test-secret",
                                    "payflow-service",
                                    60
                            )
                    ),
                    new PayflowProperties.AuthorizeNet("x", "y", "sandbox")
            );
            return new JwtService(props);
        }
    }

    @Test
    void purchase_returnsOk() throws Exception {
        when(paymentService.purchase(any())).thenReturn(
                new PaymentDtos.PaymentResponse("o1", "CAPTURED", "t1", "PURCHASE", "SUCCESS", new BigDecimal("10.00"))
        );

        mockMvc.perform(post("/api/payments/purchase")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" +
                                "\"amount\":10.00," +
                                "\"currency\":\"USD\"," +
                                "\"card\":{" +
                                "\"cardNumber\":\"4111111111111111\"," +
                                "\"expirationDate\":\"2030-12\"," +
                                "\"cardCode\":\"123\"" +
                                "}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value("o1"));
    }

    @Test
    void authorize_returnsOk() throws Exception {
        when(paymentService.authorize(any())).thenReturn(
                new PaymentDtos.PaymentResponse("o1", "AUTHORIZED", "a1", "AUTHORIZE", "SUCCESS", new BigDecimal("10.00"))
        );

        mockMvc.perform(post("/api/payments/authorize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" +
                                "\"amount\":10.00," +
                                "\"currency\":\"USD\"," +
                                "\"card\":{" +
                                "\"cardNumber\":\"4111111111111111\"," +
                                "\"expirationDate\":\"2030-12\"," +
                                "\"cardCode\":\"123\"" +
                                "}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("AUTHORIZE"));
    }

    @Test
    void capture_returnsOk() throws Exception {
        when(paymentService.capture(any())).thenReturn(
                new PaymentDtos.PaymentResponse("o1", "CAPTURED", "c1", "CAPTURE", "SUCCESS", new BigDecimal("10.00"))
        );

        mockMvc.perform(post("/api/payments/capture")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" +
                                "\"orderId\":\"o1\"," +
                                "\"amount\":10.00" +
                                "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("CAPTURE"));
    }

    @Test
    void cancel_returnsOk() throws Exception {
        when(paymentService.cancel(any())).thenReturn(
                new PaymentDtos.PaymentResponse("o1", "CANCELLED", "v1", "CANCEL", "SUCCESS", BigDecimal.ZERO)
        );

        mockMvc.perform(post("/api/payments/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"o1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("CANCEL"));
    }

    @Test
    void refund_returnsOk() throws Exception {
        when(paymentService.refund(any())).thenReturn(
                new PaymentDtos.PaymentResponse("o1", "CAPTURED", "r1", "REFUND", "SUCCESS", new BigDecimal("1.00"))
        );

        mockMvc.perform(post("/api/payments/refund")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" +
                                "\"orderId\":\"o1\"," +
                                "\"amount\":1.00," +
                                "\"card\":{" +
                                "\"cardNumber\":\"4111111111111111\"," +
                                "\"expirationDate\":\"2030-12\"," +
                                "\"cardCode\":\"123\"" +
                                "}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("REFUND"));
    }
}
