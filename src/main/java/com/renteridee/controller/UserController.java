package com.renteridee.controller;

import com.renteridee.dto.user.AvatarResponse;
import com.renteridee.dto.user.KycDocumentResponse;
import com.renteridee.dto.user.UpdateProfileRequest;
import com.renteridee.dto.user.UserProfileResponse;
import com.renteridee.security.UserPrincipal;
import com.renteridee.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "User Profile")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user profile")
    public ResponseEntity<UserProfileResponse> getMyProfile(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        UserProfileResponse profile = userService.getUserProfile(userPrincipal.getUser().getId());
        return ResponseEntity.ok(profile);
    }

    @PutMapping("/me")
    @Operation(summary = "Update current user profile")
    public ResponseEntity<UserProfileResponse> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody UpdateProfileRequest request) {
        UserProfileResponse updatedProfile = userService.updateProfile(userPrincipal.getUser().getId(), request);
        return ResponseEntity.ok(updatedProfile);
    }

    @PostMapping("/me/avatar")
    @Operation(summary = "Upload user avatar")
    public ResponseEntity<AvatarResponse> uploadAvatar(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam("file") MultipartFile file) {
        AvatarResponse response = userService.uploadAvatar(userPrincipal.getUser().getId(), file);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/me/avatar")
    @Operation(summary = "Delete user avatar")
    public ResponseEntity<AvatarResponse> deleteAvatar(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        AvatarResponse response = userService.deleteAvatar(userPrincipal.getUser().getId());
        return ResponseEntity.ok(response);
    }

    /**
     * Digital KYC document upload: College ID image and/or Driving License
     * photo, stored in Supabase Storage. Files: JPEG/PNG/WEBP, max 5MB each.
     */
    @PostMapping(value = "/me/kyc/documents", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload KYC documents (College ID image + DL photo) to Supabase Storage")
    public ResponseEntity<KycDocumentResponse> uploadKycDocuments(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(value = "collegeIdImage", required = false) MultipartFile collegeIdImage,
            @RequestParam(value = "dlPhoto", required = false) MultipartFile dlPhoto) {
        KycDocumentResponse response = userService.uploadKycDocuments(
                userPrincipal.getUser().getId(), collegeIdImage, dlPhoto);
        return ResponseEntity.ok(response);
    }
}
