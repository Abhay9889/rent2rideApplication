package com.renteridee.dto.offer;

import java.math.BigDecimal;

public record ValidateCouponResponse(
    boolean valid,
    String code,
    String discountType,
    BigDecimal discountValue,
    BigDecimal discountAmount,
    String message
) {}
