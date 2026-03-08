package com.payflow.service;

import com.payflow.dto.PaymentDtos;
import com.payflow.entity.OrderEntity;
import com.payflow.entity.PaymentTransactionEntity;
import com.payflow.entity.RefundTransactionEntity;
import com.payflow.exception.ApiException;
import com.payflow.payment_gateway.AuthorizeNetGatewayClient;
import com.payflow.repository.OrderRepository;
import com.payflow.repository.PaymentTransactionRepository;
import com.payflow.repository.RefundTransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;

@Service
public class PaymentService {

    private final OrderRepository orderRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final RefundTransactionRepository refundTransactionRepository;
    private final AuthorizeNetGatewayClient gateway;

    public PaymentService(OrderRepository orderRepository,
                          PaymentTransactionRepository paymentTransactionRepository,
                          RefundTransactionRepository refundTransactionRepository,
                          AuthorizeNetGatewayClient gateway) {
        this.orderRepository = orderRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.refundTransactionRepository = refundTransactionRepository;
        this.gateway = gateway;
    }

    @Transactional
    public PaymentDtos.PaymentResponse purchase(PaymentDtos.PurchaseRequest request) {
        OrderEntity order = new OrderEntity();
        order.setAmount(request.amount());
        order.setCurrency(request.currency());
        order.setStatus("CREATED");
        order = orderRepository.save(order);

        var result = gateway.purchase(request.amount(), request.currency(), toCard(request.card()));
        PaymentTransactionEntity tx = createPaymentTx(order, result, "PURCHASE", request.amount());

        if (result.success()) {
            order.setStatus("CAPTURED");
            orderRepository.save(order);
            return toResponse(order, tx);
        }

        order.setStatus("FAILED");
        orderRepository.save(order);
        throw new ApiException("GATEWAY_DECLINED", result.message(), HttpStatus.BAD_GATEWAY);
    }

    @Transactional
    public PaymentDtos.PaymentResponse authorize(PaymentDtos.AuthorizeRequest request) {
        OrderEntity order = new OrderEntity();
        order.setAmount(request.amount());
        order.setCurrency(request.currency());
        order.setStatus("CREATED");
        order = orderRepository.save(order);

        var result = gateway.authorize(request.amount(), request.currency(), toCard(request.card()));
        PaymentTransactionEntity tx = createPaymentTx(order, result, "AUTHORIZE", request.amount());

        if (result.success()) {
            order.setStatus("AUTHORIZED");
            orderRepository.save(order);
            return toResponse(order, tx);
        }

        order.setStatus("FAILED");
        orderRepository.save(order);
        throw new ApiException("GATEWAY_DECLINED", result.message(), HttpStatus.BAD_GATEWAY);
    }

    @Transactional
    public PaymentDtos.PaymentResponse capture(PaymentDtos.CaptureRequest request) {
        OrderEntity order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new ApiException("ORDER_NOT_FOUND", "Order not found", HttpStatus.NOT_FOUND));

        if (!"AUTHORIZED".equals(order.getStatus())) {
            throw new ApiException("INVALID_FLOW", "Order is not in AUTHORIZED state", HttpStatus.BAD_REQUEST);
        }

        String authTxnId = latestTxnId(order.getId(), "AUTHORIZE");
        var result = gateway.capture(authTxnId, request.amount());
        PaymentTransactionEntity tx = createPaymentTx(order, result, "CAPTURE", request.amount());

        if (result.success()) {
            order.setStatus("CAPTURED");
            orderRepository.save(order);
            return toResponse(order, tx);
        }

        throw new ApiException("GATEWAY_DECLINED", result.message(), HttpStatus.BAD_GATEWAY);
    }

    @Transactional
    public PaymentDtos.PaymentResponse cancel(PaymentDtos.CancelRequest request) {
        OrderEntity order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new ApiException("ORDER_NOT_FOUND", "Order not found", HttpStatus.NOT_FOUND));

        if (!"AUTHORIZED".equals(order.getStatus())) {
            throw new ApiException("INVALID_FLOW", "Only AUTHORIZED orders can be cancelled", HttpStatus.BAD_REQUEST);
        }

        String authTxnId = latestTxnId(order.getId(), "AUTHORIZE");
        var result = gateway.voidAuthorization(authTxnId);
        PaymentTransactionEntity tx = createPaymentTx(order, result, "CANCEL", BigDecimal.ZERO);

        if (result.success()) {
            order.setStatus("CANCELLED");
            orderRepository.save(order);
            return toResponse(order, tx);
        }

        throw new ApiException("GATEWAY_DECLINED", result.message(), HttpStatus.BAD_GATEWAY);
    }

    @Transactional
    public PaymentDtos.PaymentResponse refund(PaymentDtos.RefundRequest request) {
        OrderEntity order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new ApiException("ORDER_NOT_FOUND", "Order not found", HttpStatus.NOT_FOUND));

        if (!"CAPTURED".equals(order.getStatus())) {
            throw new ApiException("INVALID_FLOW", "Only CAPTURED orders can be refunded", HttpStatus.BAD_REQUEST);
        }

        BigDecimal alreadyRefunded = refundTransactionRepository.findByOrderIdOrderByTimestampAsc(order.getId()).stream()
                .filter(r -> "SUCCESS".equals(r.getStatus()))
                .map(RefundTransactionEntity::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (alreadyRefunded.add(request.amount()).compareTo(order.getAmount()) > 0) {
            throw new ApiException("INVALID_REFUND_AMOUNT", "Refund amount exceeds captured amount", HttpStatus.BAD_REQUEST);
        }

        String captureTxnId = latestTxnId(order.getId(), "CAPTURE");
        if (captureTxnId == null) {
            captureTxnId = latestTxnId(order.getId(), "PURCHASE");
        }
        if (captureTxnId == null) {
            throw new ApiException("INVALID_FLOW", "No captured transaction found to refund", HttpStatus.BAD_REQUEST);
        }

        var result = gateway.refund(captureTxnId, request.amount(), toCard(request.card()));

        RefundTransactionEntity refund = new RefundTransactionEntity();
        refund.setOrder(order);
        refund.setTransactionId(result.transactionId() == null ? "" : result.transactionId());
        refund.setTransactionType("REFUND");
        refund.setAmount(request.amount());
        refund.setStatus(result.success() ? "SUCCESS" : "FAILED");
        refund.setGatewayResponse(result.rawResponse());
        refundTransactionRepository.save(refund);

        if (result.success()) {
            // if fully refunded mark refunded
            BigDecimal totalRefunded = alreadyRefunded.add(request.amount());
            if (totalRefunded.compareTo(order.getAmount()) == 0) {
                order.setStatus("REFUNDED");
                orderRepository.save(order);
            }

            return new PaymentDtos.PaymentResponse(order.getId(), order.getStatus(), refund.getTransactionId(), "REFUND", refund.getStatus(), request.amount());
        }

        throw new ApiException("GATEWAY_DECLINED", result.message(), HttpStatus.BAD_GATEWAY);
    }

    private PaymentTransactionEntity createPaymentTx(OrderEntity order, AuthorizeNetGatewayClient.GatewayTransactionResult result,
                                                   String type, BigDecimal amount) {
        PaymentTransactionEntity tx = new PaymentTransactionEntity();
        tx.setOrder(order);
        tx.setTransactionId(result.transactionId() == null ? "" : result.transactionId());
        tx.setTransactionType(type);
        tx.setAmount(amount);
        tx.setStatus(result.success() ? "SUCCESS" : "FAILED");
        tx.setGatewayResponse(result.rawResponse());
        return paymentTransactionRepository.save(tx);
    }

    private PaymentDtos.PaymentResponse toResponse(OrderEntity order, PaymentTransactionEntity tx) {
        return new PaymentDtos.PaymentResponse(order.getId(), order.getStatus(), tx.getTransactionId(), tx.getTransactionType(), tx.getStatus(), tx.getAmount());
    }

    private AuthorizeNetGatewayClient.Card toCard(PaymentDtos.CardDetails card) {
        return new AuthorizeNetGatewayClient.Card(card.cardNumber(), card.expirationDate(), card.cardCode());
    }

    private String latestTxnId(String orderId, String transactionType) {
        return paymentTransactionRepository.findByOrderIdAndTransactionTypeOrderByTimestampAsc(orderId, transactionType)
                .stream()
                .max(Comparator.comparing(PaymentTransactionEntity::getTimestamp))
                .map(PaymentTransactionEntity::getTransactionId)
                .orElse(null);
    }
}

