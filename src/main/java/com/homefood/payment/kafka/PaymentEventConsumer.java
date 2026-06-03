package com.homefood.payment.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homefood.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventConsumer {

    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "order.placed", groupId = "payment-service")
    public void handleOrderPlaced(@Payload String message) {
        try {
            JsonNode node = objectMapper.readTree(message);
            UUID orderId = UUID.fromString(node.get("orderId").asText());
            UUID buyerId = UUID.fromString(node.get("buyerId").asText());
            BigDecimal amount = new BigDecimal(node.get("totalAmount").asText());
            boolean isFreeFood = node.has("isFreeFood") && node.get("isFreeFood").asBoolean();
            String method = node.has("paymentMethod") ? node.get("paymentMethod").asText() : "UPI";

            paymentService.initializePayment(orderId, buyerId, amount, method, isFreeFood);
            log.info("Initialized payment for order: {}", orderId);
        } catch (Exception e) {
            log.error("Error handling order.placed event: {}", e.getMessage(), e);
        }
    }

    @KafkaListener(topics = "order.cancelled", groupId = "payment-service")
    public void handleOrderCancelled(@Payload String message) {
        try {
            JsonNode node = objectMapper.readTree(message);
            UUID orderId = UUID.fromString(node.get("orderId").asText());
            paymentService.initiateRefundForCancelledOrder(orderId);
            log.info("Refund initiated for cancelled order: {}", orderId);
        } catch (Exception e) {
            log.error("Error handling order.cancelled event: {}", e.getMessage(), e);
        }
    }
}
