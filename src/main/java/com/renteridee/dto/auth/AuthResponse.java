package com.renteridee.dto.auth;

public record AuthResponse(
    String accessToken,
    String refreshToken,
    String tokenType,
    long expiresIn,
    UserSummary user,
    boolean isNewUser
) {
    public AuthResponse(String accessToken, String refreshToken, long expiresIn, UserSummary user) {
        this(accessToken, refreshToken, "Bearer", expiresIn, user, false);
    }

    public AuthResponse(String accessToken, String refreshToken, long expiresIn, UserSummary user, boolean isNewUser) {
        this(accessToken, refreshToken, "Bearer", expiresIn, user, isNewUser);
    }
}
