package com.renteridee.dto.owner;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Update a vehicle's bookable state: mark unavailable / adjust stock. */
public record VehicleAvailabilityRequest(
        Boolean isAvailable,
        @Min(0) @Max(999) Integer stockCount
) {}
