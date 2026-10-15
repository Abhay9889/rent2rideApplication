package com.renteridee.service;

import com.renteridee.config.JwtProperties;
import com.renteridee.dto.auth.*;
import com.renteridee.entity.KycVerification;
import com.renteridee.entity.User;
import com.renteridee.enums.AadhaarKycStatus;
import com.renteridee.enums.LicenseStatus;
import com.renteridee.enums.Role;
import com.renteridee.exception.DuplicateResourceException;
import com.renteridee.exception.InvalidOtpException;
import com.renteridee.exception.RateLimitExceededException;
import com.renteridee.repository.KycVerificationRepository;
import com.renteridee.repository.OwnerEmailRepository;
import com.renteridee.repository.UserRepository;
import com.renteridee.security.JwtTokenProvider;
import com.renteridee.security.RateLimiterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private KycVerificationRepository kycVerificationRepository;

    @Mock
    private OtpService otpService;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private JwtProperties jwtProperties;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RateLimiterService rateLimiterService;

    @Mock
    private OwnerEmailRepository ownerEmailRepository;

    @InjectMocks
    private AuthService authService;

    private User sampleUser;
    private final String phone = "9876543210";
    private final String clientIp = "127.0.0.1";

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(UUID.randomUUID())
                .email("rider@renteridee.com")
                .phone(phone)
                .fullName("Test Rider")
                .passwordHash("hashedPassword")
                .isActive(true)
                .roles(new HashSet<>(Collections.singletonList(Role.ROLE_RIDER)))
                .build();
    }

    @Test
    @DisplayName("sendOtp: Successful OTP generation and dispatch")
    void sendOtp_Success() {
        when(rateLimiterService.isAllowed(contains("ip:"), eq(3), eq(600))).thenReturn(true);
        when(rateLimiterService.isAllowed(contains("phone:"), eq(3), eq(600))).thenReturn(true);
        when(otpService.generateOtp()).thenReturn("123456");

        OtpSendRequest request = new OtpSendRequest(phone);
        assertDoesNotThrow(() -> authService.sendOtp(request, clientIp));

        verify(otpService).storeOtp(phone, "123456");
        verify(otpService).sendOtp(phone, "123456");
    }

    @Test
    @DisplayName("sendOtp: Throws RateLimitExceededException when rate limit is exceeded")
    void sendOtp_RateLimitExceeded_ThrowsException() {
        when(rateLimiterService.isAllowed(contains("ip:"), eq(3), eq(600))).thenReturn(false);

        OtpSendRequest request = new OtpSendRequest(phone);
        assertThrows(RateLimitExceededException.class, () -> authService.sendOtp(request, clientIp));
    }

    @Test
    @DisplayName("verifyOtp: Successful verification returns AuthResponse")
    void verifyOtp_ValidOtp_ReturnsAuthResponse() {
        when(otpService.verifyOtp(phone, "123456")).thenReturn(true);
        when(userRepository.findByPhone(phone)).thenReturn(Optional.of(sampleUser));
        when(tokenProvider.generateAccessToken(sampleUser)).thenReturn("mock-access-token");
        when(tokenProvider.generateRefreshToken(sampleUser)).thenReturn("mock-refresh-token");
        when(jwtProperties.getAccessTokenExpiry()).thenReturn(900000L);

        OtpVerifyRequest req = new OtpVerifyRequest(phone, "123456");
        AuthResponse response = authService.verifyOtp(req);

        assertNotNull(response);
        assertEquals("mock-access-token", response.accessToken());
        assertEquals("mock-refresh-token", response.refreshToken());
        assertEquals("Test Rider", response.user().fullName());
    }

    @Test
    @DisplayName("verifyOtp: Invalid OTP throws InvalidOtpException")
    void verifyOtp_InvalidOtp_ThrowsInvalidOtpException() {
        when(otpService.verifyOtp(phone, "000000")).thenReturn(false);

        OtpVerifyRequest req = new OtpVerifyRequest(phone, "000000");
        assertThrows(InvalidOtpException.class, () -> authService.verifyOtp(req));
    }

    @Test
    @DisplayName("login: Valid credentials return AuthResponse")
    void login_Success() {
        when(userRepository.findByEmail("rider@renteridee.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("password123", sampleUser.getPasswordHash())).thenReturn(true);
        when(tokenProvider.generateAccessToken(sampleUser)).thenReturn("access-token");
        when(tokenProvider.generateRefreshToken(sampleUser)).thenReturn("refresh-token");
        when(jwtProperties.getAccessTokenExpiry()).thenReturn(900000L);

        LoginRequest req = new LoginRequest("rider@renteridee.com", "password123");
        AuthResponse response = authService.login(req);

        assertNotNull(response);
        assertEquals("access-token", response.accessToken());
    }

    @Test
    @DisplayName("login: Invalid password throws BadCredentialsException")
    void login_InvalidPassword_ThrowsBadCredentialsException() {
        when(userRepository.findByEmail("rider@renteridee.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("wrongpass", sampleUser.getPasswordHash())).thenReturn(false);

        LoginRequest req = new LoginRequest("rider@renteridee.com", "wrongpass");
        assertThrows(BadCredentialsException.class, () -> authService.login(req));
    }

    @Test
    @DisplayName("signup: Successful registration with optional DL creates KYC")
    void signup_Success() {
        when(userRepository.existsByEmail("new@renteridee.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543211")).thenReturn(false);
        when(passwordEncoder.encode("secretPass123")).thenReturn("encodedSecret");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(tokenProvider.generateAccessToken(any())).thenReturn("new-access-token");
        when(tokenProvider.generateRefreshToken(any())).thenReturn("new-refresh-token");
        when(jwtProperties.getAccessTokenExpiry()).thenReturn(900000L);

        SignupRequest req = new SignupRequest("new@renteridee.com", "secretPass123", "New Rider", "9876543211", "MH0220220048192");
        AuthResponse response = authService.signup(req);

        assertNotNull(response);
        verify(kycVerificationRepository, times(1)).save(any(KycVerification.class));
    }

    @Test
    @DisplayName("signup: Duplicate email throws DuplicateResourceException")
    void signup_DuplicateEmail_ThrowsDuplicateResourceException() {
        when(userRepository.existsByEmail("existing@renteridee.com")).thenReturn(true);

        SignupRequest req = new SignupRequest("existing@renteridee.com", "secretPass123", "New Rider", "9876543211", null);
        assertThrows(DuplicateResourceException.class, () -> authService.signup(req));
    }

    @Test
    @DisplayName("refreshToken: Valid refresh token issues new tokens")
    void refreshToken_Success() {
        UUID userId = sampleUser.getId();
        when(tokenProvider.validateToken("valid-refresh-token")).thenReturn(true);
        when(tokenProvider.getUserIdFromToken("valid-refresh-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));
        when(tokenProvider.generateAccessToken(sampleUser)).thenReturn("new-access-token");
        when(tokenProvider.generateRefreshToken(sampleUser)).thenReturn("new-refresh-token");
        when(jwtProperties.getAccessTokenExpiry()).thenReturn(900000L);

        RefreshTokenRequest req = new RefreshTokenRequest("valid-refresh-token");
        AuthResponse response = authService.refreshToken(req);

        assertNotNull(response);
        assertEquals("new-access-token", response.accessToken());
    }

    @Test
    @DisplayName("refreshToken: Invalid token throws BadCredentialsException")
    void refreshToken_InvalidToken_ThrowsBadCredentialsException() {
        when(tokenProvider.validateToken("invalid-token")).thenReturn(false);

        RefreshTokenRequest req = new RefreshTokenRequest("invalid-token");
        assertThrows(BadCredentialsException.class, () -> authService.refreshToken(req));
    }
}
