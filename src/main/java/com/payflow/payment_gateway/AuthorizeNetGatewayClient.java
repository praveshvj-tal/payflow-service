package com.payflow.payment_gateway;

import java.math.BigDecimal;

public interface AuthorizeNetGatewayClient {

    GatewayTransactionResult purchase(BigDecimal amount, String currency, Card card);

    GatewayTransactionResult authorize(BigDecimal amount, String currency, Card card);

    GatewayTransactionResult capture(String authorizationTransactionId, BigDecimal amount);

    GatewayTransactionResult voidAuthorization(String authorizationTransactionId);

    GatewayTransactionResult refund(String capturedTransactionId, BigDecimal amount, Card card);

    record Card(String cardNumber, String expirationDate, String cardCode) {
    }

    record GatewayTransactionResult(String transactionId, String rawResponse, boolean success, String message) {
    }
}

