package com.homefood.payment.service;

import com.homefood.payment.entity.Payment;
import com.homefood.payment.entity.PaymentMethod;
import com.homefood.payment.entity.PaymentStatus;
import com.homefood.payment.kafka.PaymentEventProducer;
import com.homefood.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventProducer paymentEventProducer;

    @Value("${razorpay.key-id:rzp_test_mock_key}")
    private String razorpayKeyId;

    @Value("${razorpay.key-secret:mock_secret}")
    private String razorpaySecret;

    @Transactional
    public Payment initializePayment(UUID orderId, UUID buyerId, BigDecimal amount, String methodStr, boolean isFreeFood) {
        // Check for existing payment
        if (paymentRepository.findByOrderId(orderId).isPresent()) {
            return paymentRepository.findByOrderId(orderId).get();
        }

        PaymentMethod method = isFreeFood ? PaymentMethod.FREE : parseMethod(methodStr);

        Payment payment = Payment.builder()
                .orderId(orderId)
                .buyerId(buyerId)
                .amount(amount)
                .paymentMethod(method)
                .status(PaymentStatus.PENDING)
                .retryCount(0)
                .build();

        // Handle free food (zero amount or offer-based)
        if (isFreeFood || amount.compareTo(BigDecimal.ZERO) == 0) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setRazorpayPaymentId("FREE_" + UUID.randomUUID());
            payment = paymentRepository.save(payment);
            paymentEventProducer.publishPaymentProcessed(payment);
            log.info("Free food order {} auto-confirmed", orderId);
            return payment;
        }

        // Create Razorpay order (mock implementation)
        String razorpayOrderId = createRazorpayOrder(amount, orderId);
        payment.setRazorpayOrderId(razorpayOrderId);
        payment.setStatus(PaymentStatus.PROCESSING);
        payment = paymentRepository.save(payment);

        log.info("Payment initialized for order: {} with Razorpay order: {}", orderId, razorpayOrderId);
        return payment;
    }

    @Transactional
    public Payment verifyAndCompletePayment(UUID orderId, String razorpayPaymentId,
                                             String razorpayOrderId, String signature) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Payment not found for order: " + orderId));

        // Verify signature (mock)
        boolean isValid = verifyRazorpaySignature(razorpayOrderId, razorpayPaymentId, signature);

        if (isValid) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setRazorpayPaymentId(razorpayPaymentId);
            payment.setRazorpaySignature(signature);
            payment = paymentRepository.save(payment);
            paymentEventProducer.publishPaymentProcessed(payment);
            log.info("Payment verified for order: {}", orderId);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Signature verification failed");
            payment = paymentRepository.save(payment);
            paymentEventProducer.publishPaymentFailed(payment);
            log.warn("Payment signature mismatch for order: {}", orderId);
        }

        return payment;
    }

    @Transactional
    public Payment processUpiPayment(UUID orderId, String upiTransactionId) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Payment not found for order: " + orderId));

        // Simulate UPI verification (in production, call payment gateway API)
        if (upiTransactionId != null && !upiTransactionId.isBlank()) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setUpiTransactionId(upiTransactionId);
            payment = paymentRepository.save(payment);
            paymentEventProducer.publishPaymentProcessed(payment);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Invalid UPI transaction ID");
            payment = paymentRepository.save(payment);
            paymentEventProducer.publishPaymentFailed(payment);
        }

        return payment;
    }

    @Transactional
    public void initiateRefundForCancelledOrder(UUID orderId) {
        paymentRepository.findByOrderId(orderId).ifPresent(payment -> {
            if (payment.getStatus() == PaymentStatus.SUCCESS) {
                payment.setStatus(PaymentStatus.REFUND_INITIATED);
                payment.setRefundAmount(payment.getAmount());
                payment.setRefundInitiatedAt(LocalDateTime.now());

                // In production, call Razorpay refund API
                String refundId = "rfnd_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
                payment.setRefundId(refundId);

                paymentRepository.save(payment);
                paymentEventProducer.publishRefundInitiated(payment);
                log.info("Refund initiated for order: {} with refundId: {}", orderId, refundId);
            }
        });
    }

    @Transactional
    @Scheduled(fixedDelay = 300000) // Every 5 minutes
    public void processRefunds() {
        List<Payment> pendingRefunds = paymentRepository
                .findByStatusAndRetryCountLessThan(PaymentStatus.REFUND_INITIATED, 3);

        for (Payment payment : pendingRefunds) {
            try {
                // Mock: simulate refund completion
                payment.setStatus(PaymentStatus.REFUNDED);
                payment.setRefundCompletedAt(LocalDateTime.now());
                paymentRepository.save(payment);
                log.info("Refund completed for payment: {}", payment.getId());
            } catch (Exception e) {
                payment.setRetryCount(payment.getRetryCount() + 1);
                paymentRepository.save(payment);
                log.error("Refund processing failed for payment: {}", payment.getId());
            }
        }
    }

    public Payment getPaymentByOrderId(UUID orderId) {
        return paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Payment not found for order: " + orderId));
    }

    public List<Payment> getBuyerPayments(UUID buyerId) {
        return paymentRepository.findByBuyerIdOrderByCreatedAtDesc(buyerId);
    }

    private String createRazorpayOrder(BigDecimal amount, UUID orderId) {
        // Mock implementation - in production use Razorpay SDK
        // RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpaySecret);
        // JSONObject options = new JSONObject();
        // options.put("amount", amount.multiply(new BigDecimal("100")).intValue());
        // options.put("currency", "INR");
        // options.put("receipt", orderId.toString());
        // Order razorpayOrder = client.orders.create(options);
        // return razorpayOrder.get("id");
        return "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
    }

    private boolean verifyRazorpaySignature(String razorpayOrderId, String razorpayPaymentId, String signature) {
        // Mock: In production verify HMAC-SHA256 signature
        // String payload = razorpayOrderId + "|" + razorpayPaymentId;
        // String expectedSignature = HmacUtils.hmacSha256Hex(razorpaySecret, payload);
        // return expectedSignature.equals(signature);
        return signature != null && !signature.isBlank();
    }

    private PaymentMethod parseMethod(String method) {
        try {
            return PaymentMethod.valueOf(method.toUpperCase());
        } catch (Exception e) {
            return PaymentMethod.UPI;
        }
    }

    public Map<String, Object> createPaymentLink(UUID orderId) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Payment not found"));

        return Map.of(
                "orderId", orderId,
                "razorpayOrderId", payment.getRazorpayOrderId() != null ? payment.getRazorpayOrderId() : "",
                "amount", payment.getAmount(),
                "currency", "INR",
                "key", razorpayKeyId
        );
    }
}
