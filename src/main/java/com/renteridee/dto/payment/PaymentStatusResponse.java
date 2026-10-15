package com.renteridee.dto.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PaymentStatusResponse(
    String transactionRef,
    String status,
    BigDecimal amount,
    String npciTxnId,
    LocalDateTime settledAt,
    UUID bookingId,
    String bookingReference,
    String bookingStatus
) {}
