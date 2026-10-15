package com.renteridee.dto.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentReceiptResponse(
    String transactionRef,
    String bookingReference,
    String riderName,
    String riderEmail,
    String vehicleModel,
    String brandName,
    BigDecimal amount,
    BigDecimal gstAmount,
    String paymentMethod,
    String npciTxnId,
    String status,
    LocalDateTime paidAt,
    String receiptNote
) {}
