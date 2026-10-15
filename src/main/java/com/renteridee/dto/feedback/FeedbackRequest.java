package com.renteridee.dto.feedback;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record FeedbackRequest(
        String vehicleId,
        @NotBlank(message = "Vehicle model is required")
        String vehicleModel,
        String userName,
        @NotNull(message = "Rating is required")
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        Double rating,
        @NotBlank(message = "Review comment is required")
        String comment,
        Integer rideHours,
        String bookingReference
) {}
