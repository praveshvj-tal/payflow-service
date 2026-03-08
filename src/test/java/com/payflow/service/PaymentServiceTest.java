package com.payflow.service;

import com.payflow.dto.PaymentDtos;
import com.payflow.entity.OrderEntity;
import com.payflow.exception.ApiException;
import com.payflow.payment_gateway.AuthorizeNetGatewayClient;
import com.payflow.repository.OrderRepository;
import com.payflow.repository.PaymentTransactionRepository;
import com.payflow.repository.RefundTransactionRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaymentServiceTest {

    @Test
    void purchase_success_persistsAndReturns() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        when(orderRepo.save(any(OrderEntity.class))).thenAnswer(inv -> {
            OrderEntity o = inv.getArgument(0);
            // simulate DB generated id
            if (o.getId() == null) {
                try {
                    var f = OrderEntity.class.getDeclaredField("id");
                    f.setAccessible(true);
                    f.set(o, "o1");
                } catch (Exception ignored) {
                }
            }
            return o;
        });
        when(payTxRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        when(gateway.purchase(any(), anyString(), any())).thenReturn(
                new AuthorizeNetGatewayClient.GatewayTransactionResult("t1", "raw", true, "ok")
        );

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        var resp = service.purchase(new PaymentDtos.PurchaseRequest(
                new BigDecimal("10.00"),
                "USD",
                new PaymentDtos.CardDetails("4111111111111111", "2030-12", "123")
        ));

        assertEquals("o1", resp.orderId());
        assertEquals("CAPTURED", resp.orderStatus());
        assertEquals("t1", resp.transactionId());

        ArgumentCaptor<OrderEntity> oc = ArgumentCaptor.forClass(OrderEntity.class);
        verify(orderRepo, atLeastOnce()).save(oc.capture());
        assertTrue(oc.getAllValues().stream().anyMatch(o -> "CAPTURED".equals(o.getStatus())));
    }

    @Test
    void capture_requiresAuthorized() {
        var orderRepo = mock(OrderRepository.class);
        var payTxRepo = mock(PaymentTransactionRepository.class);
        var refundRepo = mock(RefundTransactionRepository.class);
        var gateway = mock(AuthorizeNetGatewayClient.class);

        OrderEntity order = new OrderEntity();
        order.setStatus("CAPTURED");
        when(orderRepo.findById("o1")).thenReturn(Optional.of(order));

        var service = new PaymentService(orderRepo, payTxRepo, refundRepo, gateway);

        ApiException ex = assertThrows(ApiException.class, () -> service.capture(new PaymentDtos.CaptureRequest("o1", new BigDecimal("1.00"))));
        assertEquals("INVALID_FLOW", ex.getCode());
    }
}
