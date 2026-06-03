package com.homefood.payment.controller;

import com.homefood.payment.entity.Payment;
import com.homefood.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/order/{orderId}")
    public ResponseEntity<Payment> getPaymentByOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(paymentService.getPaymentByOrderId(orderId));
    }

    @GetMapping("/order/{orderId}/link")
    public ResponseEntity<Map<String, Object>> getPaymentLink(@PathVariable UUID orderId) {
        return ResponseEntity.ok(paymentService.createPaymentLink(orderId));
    }

    @PostMapping("/verify")
    public ResponseEntity<Payment> verifyPayment(@RequestBody Map<String, String> body) {
        UUID orderId = UUID.fromString(body.get("orderId"));
        String razorpayPaymentId = body.get("razorpayPaymentId");
        String razorpayOrderId = body.get("razorpayOrderId");
        String signature = body.get("razorpaySignature");
        return ResponseEntity.ok(paymentService.verifyAndCompletePayment(orderId, razorpayPaymentId, razorpayOrderId, signature));
    }

    @PostMapping("/upi/confirm")
    public ResponseEntity<Payment> confirmUpiPayment(@RequestBody Map<String, String> body) {
        UUID orderId = UUID.fromString(body.get("orderId"));
        String upiTransactionId = body.get("upiTransactionId");
        return ResponseEntity.ok(paymentService.processUpiPayment(orderId, upiTransactionId));
    }

    @GetMapping("/buyer")
    public ResponseEntity<List<Payment>> getBuyerPayments(@RequestHeader("X-User-Id") UUID buyerId) {
        return ResponseEntity.ok(paymentService.getBuyerPayments(buyerId));
    }

    @PostMapping("/refund/{orderId}")
    public ResponseEntity<Map<String, String>> initiateRefund(@PathVariable UUID orderId) {
        paymentService.initiateRefundForCancelledOrder(orderId);
        return ResponseEntity.ok(Map.of("message", "Refund initiated"));
    }
}
