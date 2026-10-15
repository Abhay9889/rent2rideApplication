package com.renteridee.controller;

import com.renteridee.dto.auth.AuthResponse;
import com.renteridee.security.OAuthLoginCodeStore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Exchanges the short-lived code from the OAuth redirect for the app's JWT response. */
@RestController
@RequestMapping("/api/v1/auth/oauth2")
public class OAuth2ExchangeController {

    private final OAuthLoginCodeStore oauthLoginCodeStore;

    public OAuth2ExchangeController(OAuthLoginCodeStore oauthLoginCodeStore) {
        this.oauthLoginCodeStore = oauthLoginCodeStore;
    }

    @PostMapping("/exchange")
    public AuthResponse exchange(@Valid @RequestBody ExchangeRequest request) {
        AuthResponse authResponse = oauthLoginCodeStore.consume(request.code());
        if (authResponse == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "OAuth login code is invalid, expired, or already used.");
        }
        return authResponse;
    }

    public record ExchangeRequest(@NotBlank String code) {}
}
