package com.renteridee.dto.booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record BookingResponse(
    UUID id,
    String bookingReference,
    String vehicleModel,
    String brandName,
    String vehicleImageUrl,
    String selectedColor,
    String pickupHub,
    LocalDate startDate,
    LocalDate endDate,
    int durationDays,
    BigDecimal baseTariff,
    BigDecimal helmetRsaFee,
    BigDecimal discountAmount,
    BigDecimal gstAmount,
    BigDecimal totalAmount,
    String couponCode,
    String status,
    String deliveryMode,
    LocalDateTime createdAt,
    String rentalType,
    Integer durationHours,
    Integer extensionHours,
    LocalDateTime extendedAt
) {
    public BookingResponse(
            UUID id,
            String bookingReference,
            String vehicleModel,
            String brandName,
            String vehicleImageUrl,
            String selectedColor,
            String pickupHub,
            LocalDate startDate,
            LocalDate endDate,
            int durationDays,
            BigDecimal baseTariff,
            BigDecimal helmetRsaFee,
            BigDecimal discountAmount,
            BigDecimal gstAmount,
            BigDecimal totalAmount,
            String couponCode,
            String status,
            String deliveryMode,
            LocalDateTime createdAt
    ) {
        this(
            id, bookingReference, vehicleModel, brandName, vehicleImageUrl,
            selectedColor, pickupHub, startDate, endDate, durationDays,
            baseTariff, helmetRsaFee, discountAmount, gstAmount, totalAmount,
            couponCode, status, deliveryMode, createdAt,
            "DAILY", null, 0, null
        );
    }
}
