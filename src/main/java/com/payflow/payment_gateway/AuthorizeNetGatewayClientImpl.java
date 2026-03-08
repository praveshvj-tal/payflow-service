package com.payflow.payment_gateway;

import com.payflow.config.PayflowProperties;
import com.payflow.exception.ApiException;
import net.authorize.Environment;
import net.authorize.api.contract.v1.*;
import net.authorize.api.controller.CreateTransactionController;
import net.authorize.api.controller.base.ApiOperationBase;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class AuthorizeNetGatewayClientImpl implements AuthorizeNetGatewayClient {

    private final PayflowProperties properties;

    public AuthorizeNetGatewayClientImpl(PayflowProperties properties) {
        this.properties = properties;

        Environment env = "production".equalsIgnoreCase(properties.authorizeNet().environment())
                ? Environment.PRODUCTION
                : Environment.SANDBOX;

        ApiOperationBase.setEnvironment(env);
    }

    @Override
    public GatewayTransactionResult purchase(BigDecimal amount, String currency, Card card) {
        return createAuthCapture(amount, currency, card);
    }

    @Override
    public GatewayTransactionResult authorize(BigDecimal amount, String currency, Card card) {
        return createAuthOnly(amount, currency, card);
    }

    @Override
    public GatewayTransactionResult capture(String authorizationTransactionId, BigDecimal amount) {
        return createPriorAuthCapture(authorizationTransactionId, amount);
    }

    @Override
    public GatewayTransactionResult voidAuthorization(String authorizationTransactionId) {
        return createVoid(authorizationTransactionId);
    }

    @Override
    public GatewayTransactionResult refund(String capturedTransactionId, BigDecimal amount, Card card) {
        return createRefund(capturedTransactionId, amount, card);
    }

    private MerchantAuthenticationType merchantAuth() {
        String loginId = properties.authorizeNet().apiLoginId();
        String transactionKey = properties.authorizeNet().transactionKey();
        if (loginId == null || loginId.isBlank() || transactionKey == null || transactionKey.isBlank()) {
            throw new ApiException("GATEWAY_CONFIG_MISSING", "Authorize.Net credentials missing", HttpStatus.INTERNAL_SERVER_ERROR);
        }

        MerchantAuthenticationType merchantAuthenticationType = new MerchantAuthenticationType();
        merchantAuthenticationType.setName(loginId);
        merchantAuthenticationType.setTransactionKey(transactionKey);
        return merchantAuthenticationType;
    }

    private GatewayTransactionResult createAuthCapture(BigDecimal amount, String currency, Card card) {
        return createTransaction(TransactionTypeEnum.AUTH_CAPTURE_TRANSACTION, amount, currency, card, null);
    }

    private GatewayTransactionResult createAuthOnly(BigDecimal amount, String currency, Card card) {
        return createTransaction(TransactionTypeEnum.AUTH_ONLY_TRANSACTION, amount, currency, card, null);
    }

    private GatewayTransactionResult createPriorAuthCapture(String transId, BigDecimal amount) {
        return createTransaction(TransactionTypeEnum.PRIOR_AUTH_CAPTURE_TRANSACTION, amount, null, null, transId);
    }

    private GatewayTransactionResult createVoid(String transId) {
        return createTransaction(TransactionTypeEnum.VOID_TRANSACTION, null, null, null, transId);
    }

    private GatewayTransactionResult createRefund(String transId, BigDecimal amount, Card card) {
        return createTransaction(TransactionTypeEnum.REFUND_TRANSACTION, amount, null, card, transId);
    }

    private GatewayTransactionResult createTransaction(TransactionTypeEnum type, BigDecimal amount, String currency, Card card, String refTransId) {
        TransactionRequestType txnRequest = new TransactionRequestType();
        txnRequest.setTransactionType(type.value());
        if (amount != null) {
            txnRequest.setAmount(amount);
        }
        if (refTransId != null) {
            txnRequest.setRefTransId(refTransId);
        }

        if (card != null) {
            CreditCardType creditCard = new CreditCardType();
            creditCard.setCardNumber(card.cardNumber());
            creditCard.setExpirationDate(card.expirationDate());
            creditCard.setCardCode(card.cardCode());

            PaymentType payment = new PaymentType();
            payment.setCreditCard(creditCard);
            txnRequest.setPayment(payment);
        }

        if (currency != null) {
            txnRequest.setCurrencyCode(currency);
        }

        CreateTransactionRequest request = new CreateTransactionRequest();
        request.setMerchantAuthentication(merchantAuth());
        request.setTransactionRequest(txnRequest);

        CreateTransactionController controller = new CreateTransactionController(request);
        controller.execute();

        CreateTransactionResponse response = controller.getApiResponse();
        if (response == null) {
            return new GatewayTransactionResult(null, "null", false, "Null response from gateway");
        }

        String raw = safeToString(response);
        TransactionResponse tr = response.getTransactionResponse();

        if (response.getMessages() != null && response.getMessages().getResultCode() == MessageTypeEnum.OK
                && tr != null && tr.getMessages() != null && !tr.getMessages().getMessage().isEmpty()) {
            String txnId = tr.getTransId();
            String msg = tr.getMessages().getMessage().get(0).getDescription();
            return new GatewayTransactionResult(txnId, raw, true, msg);
        }

        String msg = "Gateway transaction failed";
        if (tr != null && tr.getErrors() != null && !tr.getErrors().getError().isEmpty()) {
            msg = tr.getErrors().getError().get(0).getErrorText();
        } else if (response.getMessages() != null && !response.getMessages().getMessage().isEmpty()) {
            msg = response.getMessages().getMessage().get(0).getText();
        }

        String txnId = tr != null ? tr.getTransId() : null;
        return new GatewayTransactionResult(txnId, raw, false, msg);
    }

    private String safeToString(CreateTransactionResponse response) {
        try {
            return response.toString();
        } catch (Exception e) {
            return "<unavailable>";
        }
    }
}
