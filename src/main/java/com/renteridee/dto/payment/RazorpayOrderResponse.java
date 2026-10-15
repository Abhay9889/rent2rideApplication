package com.renteridee.dto.payment;

import java.math.BigDecimal;

public record RazorpayOrderResponse(
    String orderId,
    String keyId,
    BigDecimal amount,
    long amountInPaise,
    String currency,
    String bookingReference,
    String transactionRef,
    String customerName,
    String customerEmail,
    String customerPhone
) {}
