package com.renteridee.dto.owner;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Owner-submitted listing for a new vehicle. Sent as the JSON "vehicle" part of
 * a multipart request alongside the required "image" part. The owner email is
 * NEVER taken from this payload — it is always the authenticated caller.
 */
public record NewVehicleRequest(
        @NotBlank @Size(max = 100) String model,
        @NotBlank @Size(max = 100) String brandName,
        @NotBlank String type,
        @NotBlank String category,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal pricePerDay,
        @DecimalMin(value = "0.0", inclusive = false) BigDecimal pricePerHour,
        @Min(1) @Max(999) Integer stockCount,
        @NotBlank @Size(max = 60) String location,
        String description,
        @Valid Specs specs
) {
    /** Free-form specification strings; seats is parsed to an Integer server-side. */
    public record Specs(
            @Size(max = 20) String engineCc,
            @Size(max = 30) String mileage,
            @Size(max = 30) String fuelType,
            @Size(max = 20) String transmission,
            String seats
    ) {}
}
