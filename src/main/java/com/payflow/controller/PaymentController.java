package com.payflow.controller;

import com.payflow.dto.PaymentDtos;
import com.payflow.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/purchase")
    public ResponseEntity<PaymentDtos.PaymentResponse> purchase(@Valid @RequestBody PaymentDtos.PurchaseRequest request) {
        return ResponseEntity.ok(paymentService.purchase(request));
    }

    @PostMapping("/authorize")
    public ResponseEntity<PaymentDtos.PaymentResponse> authorize(@Valid @RequestBody PaymentDtos.AuthorizeRequest request) {
        return ResponseEntity.ok(paymentService.authorize(request));
    }

    @PostMapping("/capture")
    public ResponseEntity<PaymentDtos.PaymentResponse> capture(@Valid @RequestBody PaymentDtos.CaptureRequest request) {
        return ResponseEntity.ok(paymentService.capture(request));
    }

    @PostMapping("/cancel")
    public ResponseEntity<PaymentDtos.PaymentResponse> cancel(@Valid @RequestBody PaymentDtos.CancelRequest request) {
        return ResponseEntity.ok(paymentService.cancel(request));
    }

    @PostMapping("/refund")
    public ResponseEntity<PaymentDtos.PaymentResponse> refund(@Valid @RequestBody PaymentDtos.RefundRequest request) {
        return ResponseEntity.ok(paymentService.refund(request));
    }
}

