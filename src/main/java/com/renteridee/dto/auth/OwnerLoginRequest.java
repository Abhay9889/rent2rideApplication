package com.renteridee.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Passwordless login for registered fleet owners. Only emails present in the
 * developer-managed owner_emails registry are accepted; everyone else must
 * use the normal email + password login.
 */
public record OwnerLoginRequest(
        @NotBlank @Email String email
) {}
