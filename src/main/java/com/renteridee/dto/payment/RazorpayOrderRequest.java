package com.renteridee.dto.payment;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record RazorpayOrderRequest(
    @NotNull UUID bookingId,
    String notes
) {}
