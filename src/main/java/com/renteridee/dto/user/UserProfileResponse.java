package com.renteridee.dto.user;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String email,
        String phone,
        String fullName,
        LocalDate dob,
        String cityHub,
        String address,
        String emergencyContact,
        String avatarUrl,
        Set<String> roles,
        KycInfo kyc,
        LocalDateTime createdAt
) {}
