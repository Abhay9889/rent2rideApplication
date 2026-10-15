package com.renteridee.dto.payment;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record UpiQrRequest(
    @NotNull UUID bookingId,
    @NotNull String paymentMethod,
    String upiVpa
) {}
