package com.renteridee.dto.owner;

import jakarta.validation.constraints.NotNull;

/** Owner-defined unavailability window (ISO yyyy-MM-dd'T'HH:mm). */
public record BlackoutRequest(
        @NotNull String startsAt,
        @NotNull String endsAt,
        String reason
) {}
