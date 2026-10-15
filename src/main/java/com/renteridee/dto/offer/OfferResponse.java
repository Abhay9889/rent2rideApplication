package com.renteridee.dto.offer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record OfferResponse(
    UUID id,
    String code,
    String discountType,
    BigDecimal discountValue,
    int minDurationDays,
    String categoryRestriction,
    LocalDate validTill,
    boolean isActive
) {}
