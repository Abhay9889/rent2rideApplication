package com.renteridee.dto.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PaymentHistoryResponse(
        UUID id,
        String transactionRef,
        UUID bookingId,
        String bookingReference,
        String paymentMethod,
        BigDecimal amount,
        String status,
        LocalDateTime createdAt,
        LocalDateTime settledAt
) {}
