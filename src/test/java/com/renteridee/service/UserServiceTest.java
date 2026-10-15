package com.renteridee.service;

import com.renteridee.dto.user.AvatarResponse;
import com.renteridee.dto.user.UpdateProfileRequest;
import com.renteridee.dto.user.UserProfileResponse;
import com.renteridee.entity.KycVerification;
import com.renteridee.entity.User;
import com.renteridee.enums.AadhaarKycStatus;
import com.renteridee.enums.LicenseStatus;
import com.renteridee.enums.Role;
import com.renteridee.exception.FileValidationException;
import com.renteridee.exception.ImmutableFieldException;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.KycVerificationRepository;
import com.renteridee.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private KycVerificationRepository kycVerificationRepository;

    @Mock
    private S3Service s3Service;

    @Mock
    private SupabaseStorageService supabaseStorageService;

    @InjectMocks
    private UserService userService;

    private UUID userId;
    private User sampleUser;
    private KycVerification sampleKyc;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();

        sampleUser = User.builder()
                .id(userId)
                .email("rider@renteridee.com")
                .fullName("Original Name")
                .phone("9876543210")
                .cityHub("Mumbai")
                .roles(new HashSet<>(Collections.singletonList(Role.ROLE_RIDER)))
                .build();

        sampleKyc = KycVerification.builder()
                .id(UUID.randomUUID())
                .user(sampleUser)
                .licenseNumber("MH0220220048192")
                .licenseStatus(LicenseStatus.APPROVED)
                .aadhaarMasked("XXXX-XXXX-4892")
                .aadhaarKycStatus(AadhaarKycStatus.VERIFIED)
                .zeroDepositEligible(true)
                .build();
    }

    @Test
    @DisplayName("getUserProfile: Returns user profile and KYC details")
    void getUserProfile_Success() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));
        when(kycVerificationRepository.findByUserId(userId)).thenReturn(Optional.of(sampleKyc));

        UserProfileResponse res = userService.getUserProfile(userId);

        assertNotNull(res);
        assertEquals("Original Name", res.fullName());
        assertNotNull(res.kyc());
        assertEquals("MH0220220048192", res.kyc().licenseNumber());
        assertTrue(res.kyc().zeroDepositEligible());
    }

    @Test
    @DisplayName("getUserProfile: Non-existent user throws ResourceNotFoundException")
    void getUserProfile_NotFound_ThrowsResourceNotFoundException() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getUserProfile(userId));
    }

    @Test
    @DisplayName("updateProfile: Successfully updates editable personal information")
    void updateProfile_Success() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        when(kycVerificationRepository.findByUserId(userId)).thenReturn(Optional.of(sampleKyc));

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFullName("Updated Name");
        req.setCityHub("Pune (Hinjewadi Hub)");

        UserProfileResponse res = userService.updateProfile(userId, req);

        assertNotNull(res);
        assertEquals("Updated Name", res.fullName());
        assertEquals("Pune (Hinjewadi Hub)", res.cityHub());
    }

    @Test
    @DisplayName("updateProfile: Attempt to modify licenseNumber throws ImmutableFieldException")
    void updateProfile_AttemptToChangeLicenseNumber_ThrowsImmutableFieldException() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setLicenseNumber("DL-NEW-FORBIDDEN");

        assertThrows(ImmutableFieldException.class, () -> userService.updateProfile(userId, req));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateProfile: Attempt to modify aadhaarMasked throws ImmutableFieldException")
    void updateProfile_AttemptToChangeAadhaarMasked_ThrowsImmutableFieldException() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setAadhaarMasked("XXXX-XXXX-9999");

        assertThrows(ImmutableFieldException.class, () -> userService.updateProfile(userId, req));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("uploadAvatar: Uploads valid image to S3 and updates user record")
    void uploadAvatar_Success() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.jpg", "image/jpeg", "image bytes".getBytes()
        );

        when(s3Service.uploadFile(anyString(), any(), eq("image/jpeg")))
                .thenReturn("https://s3.ap-south-1.amazonaws.com/renteridee-uploads/avatars/test.jpg");
        when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));

        AvatarResponse res = userService.uploadAvatar(userId, file);

        assertNotNull(res);
        assertTrue(res.avatarUrl().contains("avatar"));
        assertEquals("https://s3.ap-south-1.amazonaws.com/renteridee-uploads/avatars/test.jpg", sampleUser.getAvatarUrl());
        verify(userRepository).save(sampleUser);
    }

    @Test
    @DisplayName("uploadAvatar: Invalid file format throws FileValidationException")
    void uploadAvatar_InvalidFileType_ThrowsFileValidationException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "script.pdf", "application/pdf", "pdf content".getBytes()
        );

        assertThrows(FileValidationException.class, () -> userService.uploadAvatar(userId, file));
        verify(s3Service, never()).uploadFile(any(), any(), any());
    }

    @Test
    @DisplayName("deleteAvatar: Removes avatar from S3 and clears URL")
    void deleteAvatar_Success() {
        sampleUser.setAvatarUrl("https://s3.ap-south-1.amazonaws.com/bucket/avatars/user/pic.jpg");
        when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));

        AvatarResponse res = userService.deleteAvatar(userId);

        assertNotNull(res);
        assertNull(sampleUser.getAvatarUrl());
        verify(s3Service).deleteFile(contains("avatars/user/pic.jpg"));
        verify(userRepository).save(sampleUser);
    }
}
