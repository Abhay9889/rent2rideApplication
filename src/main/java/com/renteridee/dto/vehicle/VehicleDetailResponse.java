package com.renteridee.dto.vehicle;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record VehicleDetailResponse(
        UUID id,
        String brandId,
        String brandName,
        String brandLogoUrl,
        String model,
        String type,
        String category,
        String engineCapacity,
        String transmission,
        Integer seats,
        BigDecimal pricePerDay,
        BigDecimal pricePerHour,
        String imageUrl,
        Boolean isAvailable,
        Integer stockCount,
        String location,
        Boolean bookable,
        List<ColorSwatch> colors,
        String brandTagline,
        String brandColor,
        String defaultCoupon,
        String description,
        String fuelType,
        String mileage
) {}
