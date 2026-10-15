package com.renteridee.dto.booking;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record QuoteRequest(
    @NotNull UUID vehicleId,
    @NotNull LocalDate startDate,
    @NotNull LocalDate endDate,
    String couponCode,
    @NotNull String deliveryMode,
    String rentalType,
    Integer durationHours
) {
    public QuoteRequest(UUID vehicleId, LocalDate startDate, LocalDate endDate, String couponCode, String deliveryMode) {
        this(vehicleId, startDate, endDate, couponCode, deliveryMode, "DAILY", null);
    }
}
