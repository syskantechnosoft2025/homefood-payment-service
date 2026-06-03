package com.homefood.payment.repository;

import com.homefood.payment.entity.Payment;
import com.homefood.payment.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByOrderId(UUID orderId);

    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

    List<Payment> findByBuyerIdOrderByCreatedAtDesc(UUID buyerId);

    List<Payment> findByStatusAndRetryCountLessThan(PaymentStatus status, int maxRetries);

    @Modifying
    @Query("UPDATE Payment p SET p.status = :status, p.failureReason = :reason WHERE p.id = :id")
    void updateStatusAndReason(@Param("id") UUID id, @Param("status") PaymentStatus status, @Param("reason") String reason);
}
