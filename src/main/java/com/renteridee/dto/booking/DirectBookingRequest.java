package com.renteridee.dto.booking;

import java.time.LocalDate;

public record DirectBookingRequest(
    String vehicleId,
    String vehicleModel,
    String pickupHub,
    LocalDate startDate,
    LocalDate endDate,
    String rentalType,
    Integer durationHours,
    String customerName,
    String customerEmail,
    String customerPhone,
    String customerLicense,
    String couponCode,
    String deliveryMode,
    String idempotencyKey
) {}
