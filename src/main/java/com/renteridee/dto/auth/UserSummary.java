package com.renteridee.dto.auth;

import java.util.Set;
import java.util.UUID;

public record UserSummary(
    UUID id,
    String email,
    String phone,
    String fullName,
    String avatarUrl,
    Set<String> roles,
    boolean kycVerified
) {}
