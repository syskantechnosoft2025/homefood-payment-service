# Payment Service

Handles all payment processing including Razorpay, UPI, cards, free food, and auto-refunds.

## Payment Flow

1. Receives `order.placed` Kafka event
2. Creates Razorpay order (or auto-confirms free food)
3. Client verifies payment → POST /api/v1/payments/verify
4. Publishes `payment.processed` or `payment.failed`
5. On order cancellation: auto-initiates refund

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | /api/v1/payments/order/{orderId} | Get payment status |
| GET | /api/v1/payments/order/{orderId}/link | Get Razorpay details |
| POST | /api/v1/payments/verify | Verify card/netbanking |
| POST | /api/v1/payments/upi/confirm | Confirm UPI payment |
| GET | /api/v1/payments/buyer | Buyer payment history |
| POST | /api/v1/payments/refund/{orderId} | Manual refund trigger |
