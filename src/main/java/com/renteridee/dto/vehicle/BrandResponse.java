package com.renteridee.dto.vehicle;

public record BrandResponse(
        String id,
        String name,
        String type,
        String logoUrl,
        String tagline,
        String brandColor,
        String defaultCoupon,
        int vehicleCount
) {}
