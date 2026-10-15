package com.renteridee.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.renteridee.dto.auth.*;
import com.renteridee.exception.GlobalExceptionHandler;
import com.renteridee.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class AuthControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    private AuthResponse sampleAuthResponse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        UserSummary summary = new UserSummary(
                UUID.randomUUID(), "rider@renteridee.com", "9876543210",
                "Rider One", null, Set.of("ROLE_RIDER"), true
        );
        sampleAuthResponse = new AuthResponse("access-token-123", "refresh-token-456", 900000L, summary);
    }

    @Test
    @DisplayName("POST /api/v1/auth/otp/send: Valid 10-digit Indian phone returns 200 OK")
    void sendOtp_ValidPhone_Returns200() throws Exception {
        doNothing().when(authService).sendOtp(any(OtpSendRequest.class), anyString());

        OtpSendRequest request = new OtpSendRequest("9876543210");

        mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/v1/auth/otp/send: Invalid phone format returns 400 Bad Request")
    void sendOtp_InvalidPhone_Returns400() throws Exception {
        OtpSendRequest request = new OtpSendRequest("12345"); // invalid format

        mockMvc.perform(post("/api/v1/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/auth/otp/verify: Valid OTP returns AuthResponse")
    void verifyOtp_Returns200() throws Exception {
        when(authService.verifyOtp(any(OtpVerifyRequest.class))).thenReturn(sampleAuthResponse);

        OtpVerifyRequest request = new OtpVerifyRequest("9876543210", "123456");

        mockMvc.perform(post("/api/v1/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token-123"))
                .andExpect(jsonPath("$.user.fullName").value("Rider One"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login: Valid credentials returns 200 OK")
    void login_Returns200() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenReturn(sampleAuthResponse);

        LoginRequest request = new LoginRequest("rider@renteridee.com", "password123");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token-123"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/signup: Valid signup details returns 200 OK")
    void signup_Returns200() throws Exception {
        when(authService.signup(any(SignupRequest.class))).thenReturn(sampleAuthResponse);

        SignupRequest request = new SignupRequest(
                "rider@renteridee.com", "password123", "Rider One", "9876543210", "MH0220220048192"
        );

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token-123"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/refresh-token: Valid refresh token returns new access token")
    void refreshToken_Returns200() throws Exception {
        when(authService.refreshToken(any(RefreshTokenRequest.class))).thenReturn(sampleAuthResponse);

        RefreshTokenRequest request = new RefreshTokenRequest("refresh-token-456");

        mockMvc.perform(post("/api/v1/auth/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token-123"));
    }

    @Test
    @DisplayName("GET /api/v1/auth/oauth2/callback/google: Returns placeholder 200 OK")
    void googleCallback_Returns200() throws Exception {
        mockMvc.perform(get("/api/v1/auth/oauth2/callback/google"))
                .andExpect(status().isOk());
    }
}
