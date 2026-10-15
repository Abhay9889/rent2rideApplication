package com.renteridee.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Social sign-in request. The ONLY trusted field is providerToken: the access
 * token obtained from the provider popup, which the backend exchanges with the
 * provider (SocialIdentityVerifier). Email/name/avatar are optional cosmetic
 * fallbacks and are never used to establish identity.
 */
public record SocialLoginRequest(
    @NotBlank String provider,
    @Email String email,
    String fullName,
    String avatarUrl,
    String phone,
    String providerToken,
    String providerId
) {}
