package com.renteridee.dto.booking;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ExtendBookingRequest(
    @NotNull @Min(1) Integer additionalHours,
    String paymentMethod
) {}
