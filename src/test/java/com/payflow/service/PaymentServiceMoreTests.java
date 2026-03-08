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
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaymentServiceMoreTests {

    private static OrderRepository orderRepoWithId(String id) {
        var orderRepo = mock(OrderRepository.class);
        when(orderRepo.save(any(OrderEntity.class))).thenAnswer(inv -> {
            OrderEntity o = inv.getArgument(0);
            if (o.getId() == null) {
                try {
                    var f = OrderEntity.class.getDeclaredField("id");
                    f.setAccessible(true);
                    f.set(o, id);
                } catch (Exception ignored) {
                }
            }
            return o;
        });
        return orderRepo;
    }

    private static void setTimestamp(PaymentTransactionEntity tx, Instant timestamp) {
        try {
            var f = PaymentTransactionEntity.class.getDeclaredField("timestamp");
            f.setAccessible(true);
            f.set(tx, timestamp);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static OrderEntity orderWithIdAndStatus(String id, String status) {
        OrderEntity order = new OrderEntity();
        order.setStatus(status);
        try {
            var f = OrderEntity.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(order, id);
        } catch (Exception ignored) {
        }
        return order;
    }

    @Test
    void purchase_failed_marksOrderFailed_andThrows() {
        var orderRepo = orderRepoWithId("o1");
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        when(payTxRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(gateway.purchase(any(), anyString(), any())).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult("t1", "raw", false, "declined")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        ApiException ex = assertThrows(ApiException.class, () -> service.purchase(new PaymentDtos.PurchaseRequest(
                new BigDecimal("10.00"),
                "USD",
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        )));
        assertEquals("GATEWAY_DECLINED", ex.getCode());

        ArgumentCaptor<OrderEntity> oc = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderRepo, atLeastOnce()).save(oc.capture());
        assertTrue(oc.getAllValues().stream().anyMatch(o -> "FAILED".equals(o.getStatus())));
    }

    @Test
    void authorize_success_setsAuthorized() {
        var orderRepo = orderRepoWithId("o1");
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        when(payTxRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(gateway.authorize(any(), anyString(), any())).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult("a1", "raw", true, "ok")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        var resp = service.authorize(new PaymentDtos.AuthorizeRequest(
                new BigDecimal("10.00"),
                "USD",
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        ));

        assertEquals("AUTHORIZED", resp.orderStatus());
        assertEquals("AUTHORIZE", resp.transactionType());
        assertEquals("SUCCESS", resp.transactionStatus());
    }

    @Test
    void capture_success_usesLatestAuthorizeTransaction_andSetsCaptured() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "AUTHORIZED");
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));
        when(orderRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var older = new PaymentTransactionEntity();
        older.setTransactionId("auth-old");
        setTimestamp(older, Instant.parse("2020-01-01T00:00:00Z"));

        var newer = new PaymentTransactionEntity();
        newer.setTransactionId("auth-new");
        setTimestamp(newer, Instant.parse("2021-01-01T00:00:00Z"));

        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "AUTHORIZE"))
                .thenReturn(List.of(older, newer));

        when(payTxRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(gateway.capture(eq("auth-new"), any())).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult("c1", "raw", true, "ok")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        var resp = service.capture(new PaymentDtos.CaptureRequest("o1", new BigDecimal("10.00")));
        assertEquals("CAPTURED", resp.orderStatus());
        assertEquals("CAPTURE", resp.transactionType());
        verify(gateway).capture(eq("auth-new"), eq(new BigDecimal("10.00")));
    }

    @Test
    void cancel_success_setsCancelled_andUsesAuthorizeTxn() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "AUTHORIZED");
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));
        when(orderRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var auth = new PaymentTransactionEntity();
        auth.setTransactionId("auth-1");
        setTimestamp(auth, Instant.parse("2021-01-01T00:00:00Z"));
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "AUTHORIZE"))
                .thenReturn(List.of(auth));

        when(payTxRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(gateway.voidAuthorization("auth-1")).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult("v1", "raw", true, "ok")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        var resp = service.cancel(new PaymentDtos.CancelRequest("o1"));
        assertEquals("CANCELLED", resp.orderStatus());
        assertEquals("CANCEL", resp.transactionType());
    }

    @Test
    void refund_success_partial_doesNotMarkRefunded() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "CAPTURED");
        order.setAmount(new BigDecimal("10.00"));
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));
        when(orderRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // refund history: none
        when(refundRepo.findByOrderIdOrderByTimestampAsc("o1")).thenReturn(List.of());
        when(refundRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // capture transaction exists
        var captureTx = new PaymentTransactionEntity();
        captureTx.setTransactionId("cap-1");
        setTimestamp(captureTx, Instant.parse("2021-01-01T00:00:00Z"));
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "CAPTURE"))
                .thenReturn(List.of(captureTx));
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "PURCHASE"))
                .thenReturn(List.of());

        when(gateway.refund(eq("cap-1"), eq(new BigDecimal("3.00")), any())).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult(null, "raw", true, "ok")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        var resp = service.refund(new PaymentDtos.RefundRequest(
                "o1",
                new BigDecimal("3.00"),
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        ));

        assertEquals("CAPTURED", resp.orderStatus()); // not fully refunded
        assertEquals("REFUND", resp.transactionType());
        assertEquals("SUCCESS", resp.transactionStatus());
        assertEquals("", resp.transactionId()); // null transaction id normalized
    }

    @Test
    void refund_full_marksOrderRefunded() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "CAPTURED");
        order.setAmount(new BigDecimal("10.00"));
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));
        when(orderRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        when(refundRepo.findByOrderIdOrderByTimestampAsc("o1")).thenReturn(List.of());
        when(refundRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var purchaseTx = new PaymentTransactionEntity();
        purchaseTx.setTransactionId("p1");
        setTimestamp(purchaseTx, Instant.parse("2021-01-01T00:00:00Z"));
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "CAPTURE")).thenReturn(List.of());
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "PURCHASE")).thenReturn(List.of(purchaseTx));

        when(gateway.refund(eq("p1"), eq(new BigDecimal("10.00")), any())).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult("r1", "raw", true, "ok")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        var resp = service.refund(new PaymentDtos.RefundRequest(
                "o1",
                new BigDecimal("10.00"),
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        ));

        assertEquals("REFUNDED", resp.orderStatus());
        assertEquals("r1", resp.transactionId());

        verify(orderRepo, atLeastOnce()).save(argThat(o -> "REFUNDED".equals(o.getStatus())));
    }

    @Test
    void refund_rejectsWhenAmountExceedsRemaining() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "CAPTURED");
        order.setAmount(new BigDecimal("10.00"));
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));

        RefundTransactionEntity prior = new RefundTransactionEntity();
        prior.setStatus("SUCCESS");
        prior.setAmount(new BigDecimal("8.00"));
        when(refundRepo.findByOrderIdOrderByTimestampAsc("o1")).thenReturn(List.of(prior));

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        ApiException ex = assertThrows(ApiException.class, () -> service.refund(new PaymentDtos.RefundRequest(
                "o1",
                new BigDecimal("3.00"),
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        )));
        assertEquals("INVALID_REFUND_AMOUNT", ex.getCode());
        verifyNoInteractions(gateway);
    }

    @Test
    void refund_requiresCaptured() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "AUTHORIZED");
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        ApiException ex = assertThrows(ApiException.class, () -> service.refund(new PaymentDtos.RefundRequest(
                "o1",
                new BigDecimal("1.00"),
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        )));
        assertEquals("INVALID_FLOW", ex.getCode());
    }

    @Test
    void refund_requiresCaptureTransaction() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "CAPTURED");
        order.setAmount(new BigDecimal("10.00"));
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));

        when(refundRepo.findByOrderIdOrderByTimestampAsc("o1")).thenReturn(List.of());
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "CAPTURE")).thenReturn(List.of());
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "PURCHASE")).thenReturn(List.of());

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        ApiException ex = assertThrows(ApiException.class, () -> service.refund(new PaymentDtos.RefundRequest(
                "o1",
                new BigDecimal("1.00"),
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        )));
        assertEquals("INVALID_FLOW", ex.getCode());
        verifyNoInteractions(gateway);
    }

    @Test
    void refund_gatewayDeclined_throwsBadGateway_andPersistsRefundFailed() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = orderWithIdAndStatus("o1", "CAPTURED");
        order.setAmount(new BigDecimal("10.00"));
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));

        when(refundRepo.findByOrderIdOrderByTimestampAsc("o1")).thenReturn(List.of());
        when(refundRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var captureTx = new PaymentTransactionEntity();
        captureTx.setTransactionId("cap-1");
        setTimestamp(captureTx, Instant.parse("2021-01-01T00:00:00Z"));
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "CAPTURE")).thenReturn(List.of(captureTx));
        when(payTxRepo.findByOrderIdAndTransactionTypeOrderByTimestampAsc("o1", "PURCHASE")).thenReturn(List.of());

        when(gateway.refund(eq("cap-1"), any(), any())).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult("", "raw", false, "declined")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        ApiException ex = assertThrows(ApiException.class, () -> service.refund(new PaymentDtos.RefundRequest(
                "o1",
                new BigDecimal("1.00"),
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        )));
        assertEquals("GATEWAY_DECLINED", ex.getCode());

        verify(refundRepo).save(argThat(r -> "FAILED".equals(r.getStatus())));
    }
}

