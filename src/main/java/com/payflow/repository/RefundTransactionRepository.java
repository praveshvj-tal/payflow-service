package com.payflow.repository;

import com.payflow.entity.RefundTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RefundTransactionRepository extends JpaRepository<RefundTransactionEntity, String> {
    List<RefundTransactionEntity> findByOrderIdOrderByTimestampAsc(String orderId);
}

