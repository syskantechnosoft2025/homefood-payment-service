package com.homefood.payment.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homefood.payment.entity.Payment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void publishPaymentProcessed(Payment payment) {
        try {
            String event = objectMapper.writeValueAsString(Map.of(
                    "type", "PAYMENT_PROCESSED",
                    "orderId", payment.getOrderId().toString(),
                    "paymentId", payment.getId().toString(),
                    "razorpayPaymentId", payment.getRazorpayPaymentId() != null ? payment.getRazorpayPaymentId() : "",
                    "amount", payment.getAmount().toString(),
                    "method", payment.getPaymentMethod().name()
            ));
            kafkaTemplate.send("payment.processed", payment.getOrderId().toString(), event);
            log.info("Published payment.processed for order: {}", payment.getOrderId());
        } catch (Exception e) {
            log.error("Failed to publish payment.processed: {}", e.getMessage());
        }
    }

    public void publishPaymentFailed(Payment payment) {
        try {
            String event = objectMapper.writeValueAsString(Map.of(
                    "type", "PAYMENT_FAILED",
                    "orderId", payment.getOrderId().toString(),
                    "paymentId", payment.getId().toString(),
                    "reason", payment.getFailureReason() != null ? payment.getFailureReason() : "Unknown"
            ));
            kafkaTemplate.send("payment.failed", payment.getOrderId().toString(), event);
            log.info("Published payment.failed for order: {}", payment.getOrderId());
        } catch (Exception e) {
            log.error("Failed to publish payment.failed: {}", e.getMessage());
        }
    }

    public void publishRefundInitiated(Payment payment) {
        try {
            String event = objectMapper.writeValueAsString(Map.of(
                    "type", "REFUND_INITIATED",
                    "orderId", payment.getOrderId().toString(),
                    "paymentId", payment.getId().toString(),
                    "refundAmount", payment.getRefundAmount().toString()
            ));
            kafkaTemplate.send("payment.refund", payment.getOrderId().toString(), event);
            log.info("Published refund initiated for payment: {}", payment.getId());
        } catch (Exception e) {
            log.error("Failed to publish refund event: {}", e.getMessage());
        }
    }
}
