package com.renteridee.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.renteridee.dto.user.AvatarResponse;
import com.renteridee.dto.user.UpdateProfileRequest;
import com.renteridee.dto.user.UserProfileResponse;
import com.renteridee.entity.User;
import com.renteridee.enums.Role;
import com.renteridee.exception.GlobalExceptionHandler;
import com.renteridee.exception.ImmutableFieldException;
import com.renteridee.security.UserPrincipal;
import com.renteridee.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class UserControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private UserService userService;

    @InjectMocks
    private UserController userController;

    private User sampleUser;
    private UserPrincipal testPrincipal;
    private UserProfileResponse sampleProfile;

    @BeforeEach
    void setUp() {
        UUID userId = UUID.randomUUID();
        sampleUser = User.builder()
                .id(userId)
                .email("rider@renteridee.com")
                .fullName("Test Rider")
                .phone("9876543210")
                .isActive(true)
                .roles(new HashSet<>(Set.of(Role.ROLE_RIDER)))
                .build();
        testPrincipal = new UserPrincipal(sampleUser);

        sampleProfile = new UserProfileResponse(
                userId, "rider@renteridee.com", "9876543210", "Test Rider",
                LocalDate.of(1995, 5, 15), "Mumbai (BKC Hub)", "Bandr East", "9876543211",
                "https://s3.ap-south-1.amazonaws.com/renteridee-uploads/avatars/pic.jpg",
                Set.of("ROLE_RIDER"), null, LocalDateTime.now()
        );

        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return testPrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(userController)
                .setCustomArgumentResolvers(principalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/users/me: Returns 200 with UserProfileResponse")
    void getMe_Returns200() throws Exception {
        when(userService.getUserProfile(sampleUser.getId())).thenReturn(sampleProfile);

        mockMvc.perform(get("/api/v1/users/me")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Test Rider"))
                .andExpect(jsonPath("$.email").value("rider@renteridee.com"));
    }

    @Test
    @DisplayName("PUT /api/v1/users/me: Updates profile returns 200 OK")
    void updateMe_EditableUpdates_Returns200() throws Exception {
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setFullName("Updated Rider");
        request.setCityHub("Pune (Hinjewadi Hub)");

        UserProfileResponse updatedProfile = new UserProfileResponse(
                sampleUser.getId(), "rider@renteridee.com", "9876543210", "Updated Rider",
                null, "Pune (Hinjewadi Hub)", null, null, null, Set.of("ROLE_RIDER"), null, LocalDateTime.now()
        );

        when(userService.updateProfile(eq(sampleUser.getId()), any(UpdateProfileRequest.class)))
                .thenReturn(updatedProfile);

        mockMvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Updated Rider"));
    }

    @Test
    @DisplayName("PUT /api/v1/users/me with licenseNumber: Returns 403 Forbidden")
    void updateMe_WithLicenseNumber_Returns403() throws Exception {
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setLicenseNumber("MH0220220048192");

        when(userService.updateProfile(eq(sampleUser.getId()), any(UpdateProfileRequest.class)))
                .thenThrow(new ImmutableFieldException("licenseNumber"));

        mockMvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Immutable Field Update Attempted"));
    }

    @Test
    @DisplayName("POST /api/v1/users/me/avatar: Multipart upload returns 200 OK")
    void uploadAvatar_Returns200() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.jpg", "image/jpeg", "image content".getBytes()
        );

        when(userService.uploadAvatar(eq(sampleUser.getId()), any()))
                .thenReturn(new AvatarResponse("https://cdn.renteridee.com/avatar.jpg", "Uploaded successfully"));

        mockMvc.perform(multipart("/api/v1/users/me/avatar").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value("https://cdn.renteridee.com/avatar.jpg"));
    }

    @Test
    @DisplayName("DELETE /api/v1/users/me/avatar: Removes avatar returns 200 OK")
    void deleteAvatar_Returns200() throws Exception {
        when(userService.deleteAvatar(sampleUser.getId()))
                .thenReturn(new AvatarResponse(null, "Avatar removed"));

        mockMvc.perform(delete("/api/v1/users/me/avatar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Avatar removed"));
    }
}
