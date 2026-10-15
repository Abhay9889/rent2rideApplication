package com.renteridee.dto.booking;

import java.math.BigDecimal;

public record QuoteResponse(
    String vehicleModel,
    String brandName,
    int durationDays,
    BigDecimal baseTariff,
    BigDecimal helmetRsaFee,
    BigDecimal discountAmount,
    String couponApplied,
    BigDecimal gstAmount,
    BigDecimal totalAmount,
    String breakdownNote
) {}
