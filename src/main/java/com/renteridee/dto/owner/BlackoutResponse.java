package com.renteridee.dto.owner;

import java.time.LocalDateTime;
import java.util.UUID;

public record BlackoutResponse(
        UUID id,
        UUID vehicleId,
        String vehicleModel,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        String reason
) {}
