package com.renteridee.security;

import com.renteridee.config.JwtProperties;
import com.renteridee.entity.User;
import com.renteridee.enums.Role;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtTokenProviderTest {

    @Mock
    private JwtProperties jwtProperties;

    @InjectMocks
    private JwtTokenProvider jwtTokenProvider;

    private User testUser;
    private final String SECRET_KEY = "ThisIsASecretKeyForTestingJwtTokenProviderAndItIsLongEnoughForHmacSha256!";

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(UUID.randomUUID())
                .email("rider@renteridee.com")
                .phone("9876543210")
                .fullName("Test Rider")
                .roles(new HashSet<>(Set.of(Role.ROLE_RIDER, Role.ROLE_ADMIN)))
                .build();
    }

    @Test
    @DisplayName("Generate Access Token: Contains User ID, Email, and Roles")
    void generateAccessToken_ContainsUserIdAndEmailAndRolesClaims() {
        when(jwtProperties.getSecret()).thenReturn(SECRET_KEY);
        when(jwtProperties.getAccessTokenExpiry()).thenReturn(3600000L);

        String token = jwtTokenProvider.generateAccessToken(testUser);

        assertNotNull(token);
        Claims claims = jwtTokenProvider.getClaimsFromToken(token);
        assertEquals(testUser.getId().toString(), claims.getSubject());
        assertEquals(testUser.getEmail(), claims.get("email"));

        @SuppressWarnings("unchecked")
        Collection<String> roles = (Collection<String>) claims.get("roles");
        assertNotNull(roles);
        assertTrue(roles.contains("ROLE_RIDER"));
        assertTrue(roles.contains("ROLE_ADMIN"));
    }

    @Test
    @DisplayName("Generate Refresh Token: Contains User ID")
    void generateRefreshToken_ContainsUserId() {
        when(jwtProperties.getSecret()).thenReturn(SECRET_KEY);
        when(jwtProperties.getRefreshTokenExpiry()).thenReturn(604800000L);

        String refreshToken = jwtTokenProvider.generateRefreshToken(testUser);

        assertNotNull(refreshToken);
        Claims claims = jwtTokenProvider.getClaimsFromToken(refreshToken);
        assertEquals(testUser.getId().toString(), claims.getSubject());
    }

    @Test
    @DisplayName("Validate Token: Valid token returns true")
    void validateToken_ValidToken_ReturnsTrue() {
        when(jwtProperties.getSecret()).thenReturn(SECRET_KEY);
        when(jwtProperties.getAccessTokenExpiry()).thenReturn(3600000L);

        String token = jwtTokenProvider.generateAccessToken(testUser);

        assertTrue(jwtTokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("Validate Token: Invalid or tampered token returns false")
    void validateToken_InvalidToken_ReturnsFalse() {
        when(jwtProperties.getSecret()).thenReturn(SECRET_KEY);

        assertFalse(jwtTokenProvider.validateToken("invalid.jwt.token"));
    }

    @Test
    @DisplayName("Get User ID From Token: Returns correct UUID")
    void getUserIdFromToken_ReturnsCorrectUUID() {
        when(jwtProperties.getSecret()).thenReturn(SECRET_KEY);
        when(jwtProperties.getAccessTokenExpiry()).thenReturn(3600000L);

        String token = jwtTokenProvider.generateAccessToken(testUser);
        UUID extractedId = jwtTokenProvider.getUserIdFromToken(token);

        assertEquals(testUser.getId(), extractedId);
    }
}
