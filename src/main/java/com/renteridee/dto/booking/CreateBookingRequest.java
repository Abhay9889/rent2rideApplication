package com.renteridee.dto.booking;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record CreateBookingRequest(
    @NotNull UUID vehicleId,
    String selectedColor,
    @NotNull String pickupHub,
    @NotNull LocalDate startDate,
    @NotNull LocalDate endDate,
    String couponCode,
    @NotNull String deliveryMode,
    String idempotencyKey,
    String rentalType,
    Integer durationHours
) {
    public CreateBookingRequest(
            UUID vehicleId,
            String selectedColor,
            String pickupHub,
            LocalDate startDate,
            LocalDate endDate,
            String couponCode,
            String deliveryMode,
            String idempotencyKey
    ) {
        this(vehicleId, selectedColor != null ? selectedColor : "Standard", pickupHub, startDate, endDate, couponCode, deliveryMode, idempotencyKey, "DAILY", null);
    }
}
