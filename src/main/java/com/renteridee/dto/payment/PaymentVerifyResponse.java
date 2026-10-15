package com.renteridee.dto.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentVerifyResponse(
    String transactionRef,
    String status,
    String npciTxnId,
    String bookingReference,
    BigDecimal amount,
    LocalDateTime settledAt
) {}
