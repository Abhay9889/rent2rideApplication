package com.renteridee.dto.owner;

import java.time.LocalDateTime;
import java.util.UUID;

public record OwnerEmailResponse(
        UUID id,
        String email,
        String displayName,
        String note,
        boolean isActive,
        String addedBy,
        LocalDateTime createdAt
) {}
