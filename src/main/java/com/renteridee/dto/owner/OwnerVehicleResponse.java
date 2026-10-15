package com.renteridee.dto.owner;

import java.util.List;

/** Owner view of one of their vehicles incl. availability + blackout windows. */
public record OwnerVehicleResponse(
        String id,
        String model,
        String brandName,
        String type,
        String category,
        String imageUrl,
        Double pricePerDay,
        Double pricePerHour,
        boolean isAvailable,
        int stockCount,
        String location,
        String ownerEmail,
        List<BlackoutResponse> blackouts
) {}
