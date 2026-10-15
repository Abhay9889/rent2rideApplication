package com.renteridee.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SocialLoginRequest(
    @NotBlank String provider,
    @NotBlank @Email String email,
    String fullName,
    String avatarUrl,
    String phone,
    String providerToken,
    String providerId
) {}
