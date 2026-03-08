package com.payflow.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public class PaymentDtos {

    public record CardDetails(
            @NotBlank String cardNumber,
            @NotBlank String expirationDate,
            @NotBlank String cardCode
    ) {
    }

    public record PurchaseRequest(
            @NotNull @Positive BigDecimal amount,
            @NotBlank @Size(min = 3, max = 3) String currency,
            @NotNull CardDetails card
    ) {
    }

    public record AuthorizeRequest(
            @NotNull @Positive BigDecimal amount,
            @NotBlank @Size(min = 3, max = 3) String currency,
            @NotNull CardDetails card
    ) {
    }

    public record CaptureRequest(
            @NotBlank String orderId,
            @NotNull @Positive BigDecimal amount
    ) {
    }

    public record CancelRequest(
            @NotBlank String orderId
    ) {
    }

    public record RefundRequest(
            @NotBlank String orderId,
            @NotNull @Positive BigDecimal amount,
            @NotNull CardDetails card
    ) {
    }

    public record PaymentResponse(
            String orderId,
            String orderStatus,
            String transactionId,
            String transactionType,
            String transactionStatus,
            BigDecimal amount
    ) {
    }

    public record ErrorResponse(String errorCode, String message) {
    }
}

