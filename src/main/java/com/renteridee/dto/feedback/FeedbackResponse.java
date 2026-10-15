package com.renteridee.dto.feedback;

import java.time.LocalDateTime;
import java.util.UUID;

public record FeedbackResponse(
        UUID id,
        String vehicleId,
        String vehicleModel,
        String userName,
        Double rating,
        String comment,
        Integer rideHours,
        String bookingReference,
        LocalDateTime createdAt
) {}
