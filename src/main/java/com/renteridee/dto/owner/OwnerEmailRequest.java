package com.renteridee.dto.owner;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Request to register a fleet-owner email (developer only). */
public record OwnerEmailRequest(
        @NotBlank @Email String email,
        String displayName,
        String note
) {}
