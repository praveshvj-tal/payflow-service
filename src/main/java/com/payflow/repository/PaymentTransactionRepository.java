package com.payflow.repository;

import com.payflow.entity.PaymentTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransactionEntity, String> {
    List<PaymentTransactionEntity> findByOrderIdOrderByTimestampAsc(String orderId);
    List<PaymentTransactionEntity> findByOrderIdAndTransactionTypeOrderByTimestampAsc(String orderId, String transactionType);
}

