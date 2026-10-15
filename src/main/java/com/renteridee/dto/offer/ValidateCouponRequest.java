package com.renteridee.dto.offer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record ValidateCouponRequest(
    @NotBlank String couponCode,
    @NotNull UUID vehicleId,
    @NotNull LocalDate startDate,
    @NotNull LocalDate endDate
) {}
