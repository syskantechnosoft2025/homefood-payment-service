package com.homefood.payment.service;

import com.homefood.payment.entity.Payment;
import com.homefood.payment.entity.PaymentMethod;
import com.homefood.payment.entity.PaymentStatus;
import com.homefood.payment.kafka.PaymentEventProducer;
import com.homefood.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PaymentService Unit Tests")
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventProducer paymentEventProducer;

    @InjectMocks
    private PaymentService paymentService;

    private UUID orderId;
    private UUID buyerId;
    private Payment testPayment;

    @BeforeEach
    void setUp() {
        orderId = UUID.randomUUID();
        buyerId = UUID.randomUUID();

        testPayment = Payment.builder()
                .id(UUID.randomUUID())
                .orderId(orderId)
                .buyerId(buyerId)
                .amount(new BigDecimal("210.00"))
                .paymentMethod(PaymentMethod.UPI)
                .status(PaymentStatus.SUCCESS)
                .razorpayPaymentId("pay_mock123")
                .build();
    }

    @Test
    @DisplayName("Should auto-confirm free food order")
    void shouldAutoConfirmFreeFood() {
        when(paymentRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(paymentEventProducer).publishPaymentProcessed(any());

        Payment payment = paymentService.initializePayment(orderId, buyerId, BigDecimal.ZERO, "UPI", true);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(payment.getPaymentMethod()).isEqualTo(PaymentMethod.FREE);
        verify(paymentEventProducer).publishPaymentProcessed(any());
    }

    @Test
    @DisplayName("Should initialize payment for paid order")
    void shouldInitializePaymentForPaidOrder() {
        when(paymentRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Payment payment = paymentService.initializePayment(orderId, buyerId, new BigDecimal("210.00"), "UPI", false);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
        assertThat(payment.getRazorpayOrderId()).isNotNull();
        verify(paymentEventProducer, never()).publishPaymentProcessed(any());
    }

    @Test
    @DisplayName("Should initiate refund for cancelled order")
    void shouldInitiateRefund() {
        when(paymentRepository.findByOrderId(orderId)).thenReturn(Optional.of(testPayment));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(paymentEventProducer).publishRefundInitiated(any());

        paymentService.initiateRefundForCancelledOrder(orderId);

        verify(paymentRepository).save(argThat(p ->
                p.getStatus() == PaymentStatus.REFUND_INITIATED &&
                p.getRefundAmount().compareTo(new BigDecimal("210.00")) == 0));
        verify(paymentEventProducer).publishRefundInitiated(any());
    }

    @Test
    @DisplayName("Should verify UPI payment successfully")
    void shouldVerifyUpiPayment() {
        testPayment.setStatus(PaymentStatus.PROCESSING);
        when(paymentRepository.findByOrderId(orderId)).thenReturn(Optional.of(testPayment));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(paymentEventProducer).publishPaymentProcessed(any());

        Payment result = paymentService.processUpiPayment(orderId, "upi_txn_12345");

        assertThat(result.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(result.getUpiTransactionId()).isEqualTo("upi_txn_12345");
    }
}
