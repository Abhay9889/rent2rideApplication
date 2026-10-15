package com.renteridee.service;

import com.renteridee.dto.user.AvatarResponse;
import com.renteridee.dto.user.KycDocumentResponse;
import com.renteridee.dto.user.KycInfo;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final KycVerificationRepository kycVerificationRepository;
    private final S3Service s3Service;
    private final SupabaseStorageService supabaseStorageService;

    public UserService(UserRepository userRepository, KycVerificationRepository kycVerificationRepository,
                       S3Service s3Service, SupabaseStorageService supabaseStorageService) {
        this.userRepository = userRepository;
        this.kycVerificationRepository = kycVerificationRepository;
        this.s3Service = s3Service;
        this.supabaseStorageService = supabaseStorageService;
    }

    public UserProfileResponse getUserProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));
        
        Optional<KycVerification> kycOpt = kycVerificationRepository.findByUserId(userId);
        
        return mapToResponse(user, kycOpt.orElse(null));
    }

    public UserProfileResponse updateProfile(UUID userId, UpdateProfileRequest req) {
        if (req.getLicenseNumber() != null) {
            throw new ImmutableFieldException("licenseNumber");
        }
        if (req.getAadhaarMasked() != null) {
            throw new ImmutableFieldException("aadhaarMasked");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));

        if (req.getFullName() != null) user.setFullName(req.getFullName());
        if (req.getDob() != null) user.setDob(req.getDob());
        if (req.getPhone() != null) user.setPhone(req.getPhone());
        if (req.getEmail() != null && !req.getEmail().trim().isEmpty()) {
            String newEmail = req.getEmail().trim().toLowerCase();
            if (!newEmail.equalsIgnoreCase(user.getEmail())) {
                if (userRepository.existsByEmail(newEmail)) {
                    throw new com.renteridee.exception.DuplicateResourceException("Email is already in use");
                }
                user.setEmail(newEmail);
            }
        }
        if (req.getCityHub() != null) user.setCityHub(req.getCityHub());
        if (req.getAddress() != null) user.setAddress(req.getAddress());
        if (req.getEmergencyContact() != null) user.setEmergencyContact(req.getEmergencyContact());

        user = userRepository.save(user);
        
        Optional<KycVerification> kycOpt = kycVerificationRepository.findByUserId(userId);
        return mapToResponse(user, kycOpt.orElse(null));
    }

    public AvatarResponse uploadAvatar(UUID userId, MultipartFile file) {
        if (file.isEmpty()) {
            throw new FileValidationException("File is empty");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new FileValidationException("File size exceeds 5MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || (!contentType.equals("image/jpeg") && !contentType.equals("image/png") && !contentType.equals("image/webp"))) {
            throw new FileValidationException("Invalid file type. Only JPEG, PNG, and WEBP are allowed.");
        }

        String ext = switch (contentType) {
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "jpg";
        };

        String key = "avatars/" + userId + "/" + UUID.randomUUID() + "." + ext;

        try {
            // Supabase Storage is the primary store; S3/MinIO only as a legacy fallback.
            String avatarUrl = supabaseStorageService.isConfigured()
                    ? supabaseStorageService.uploadFile(file, key)
                    : s3Service.uploadFile(key, file.getBytes(), contentType);

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));
            user.setAvatarUrl(avatarUrl);
            userRepository.save(user);

            return new AvatarResponse(avatarUrl, "Avatar uploaded successfully");
        } catch (IOException e) {
            throw new FileValidationException("Failed to read file content");
        }
    }

    public AvatarResponse deleteAvatar(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));

        if (user.getAvatarUrl() != null) {
            try {
                String avatarUrl = user.getAvatarUrl();
                if (avatarUrl.contains("/storage/v1/object/")) {
                    // Supabase URL: .../storage/v1/object/public/<bucket>/<path>
                    String marker = "/object/public/" + extractSegment(avatarUrl, "object/public/", 1) + "/";
                    int idx = avatarUrl.indexOf(marker);
                    if (idx >= 0) {
                        supabaseStorageService.deleteFile(avatarUrl.substring(idx + marker.length()));
                    }
                } else {
                    java.net.URL url = new java.net.URL(avatarUrl);
                    String path = url.getPath();
                    String key = path.startsWith("/") ? path.substring(1) : path;
                    s3Service.deleteFile(key);
                }
            } catch (Exception e) {
                // Ignore parse errors, just clear the field
            }
            user.setAvatarUrl(null);
            userRepository.save(user);
        }

        return new AvatarResponse(null, "Avatar removed");
    }

    /**
     * Stores the rider's College ID image and Driving License photo in
     * Supabase Storage and attaches the public URLs to the KYC record.
     * Both files are optional, but at least one must be provided.
     */
    public KycDocumentResponse uploadKycDocuments(UUID userId, MultipartFile collegeIdImage, MultipartFile dlPhoto) {
        boolean hasCollegeId = collegeIdImage != null && !collegeIdImage.isEmpty();
        boolean hasDlPhoto = dlPhoto != null && !dlPhoto.isEmpty();
        if (!hasCollegeId && !hasDlPhoto) {
            throw new FileValidationException("Upload at least one document: College ID image or DL photo.");
        }

        if (hasCollegeId) {
            validateDocument(collegeIdImage, "College ID image");
        }
        if (hasDlPhoto) {
            validateDocument(dlPhoto, "DL photo");
        }

        // Ensure a KYC record exists for this rider
        KycVerification kyc = kycVerificationRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));
            KycVerification created = KycVerification.builder()
                    .user(user)
                    .licenseStatus(LicenseStatus.PENDING)
                    .aadhaarKycStatus(AadhaarKycStatus.PENDING)
                    .zeroDepositEligible(true)
                    .build();
            return kycVerificationRepository.save(created);
        });

        String collegeIdUrl = kyc.getCollegeIdUrl();
        String dlPhotoUrl = kyc.getDlPhotoUrl();

        if (hasCollegeId) {
            String ext = extensionFor(collegeIdImage.getContentType());
            String path = "kyc/" + userId + "/college-id/" + UUID.randomUUID() + "." + ext;
            collegeIdUrl = supabaseStorageService.uploadFile(collegeIdImage, path);
        }
        if (hasDlPhoto) {
            String ext = extensionFor(dlPhoto.getContentType());
            String path = "kyc/" + userId + "/dl/" + UUID.randomUUID() + "." + ext;
            dlPhotoUrl = supabaseStorageService.uploadFile(dlPhoto, path);
        }

        kyc.setCollegeIdUrl(collegeIdUrl);
        kyc.setDlPhotoUrl(dlPhotoUrl);
        kycVerificationRepository.save(kyc);

        return new KycDocumentResponse(collegeIdUrl, dlPhotoUrl,
                "KYC documents uploaded successfully. Verification is usually completed within 2 minutes.");
    }

    private void validateDocument(MultipartFile file, String label) {
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new FileValidationException(label + " exceeds the 5MB limit.");
        }
        String contentType = file.getContentType();
        boolean allowed = contentType != null && (contentType.equals("image/jpeg")
                || contentType.equals("image/png")
                || contentType.equals("image/webp"));
        if (!allowed) {
            throw new FileValidationException(label + " must be a JPEG, PNG or WEBP image.");
        }
    }

    private String extensionFor(String contentType) {
        if (contentType == null) return "jpg";
        return switch (contentType) {
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "jpg";
        };
    }

    private String extractSegment(String url, String after, int index) {
        int start = url.indexOf(after);
        if (start < 0) return "";
        String rest = url.substring(start + after.length());
        String[] parts = rest.split("/");
        return parts.length > 0 ? parts[0] : "";
    }

    private UserProfileResponse mapToResponse(User user, KycVerification kyc) {
        KycInfo kycInfo = null;
        if (kyc != null) {
            kycInfo = new KycInfo(
                    kyc.getLicenseNumber(),
                    kyc.getLicenseStatus() != null ? kyc.getLicenseStatus().name() : null,
                    kyc.getAllowedVehicleClasses(),
                    kyc.getAadhaarMasked(),
                    kyc.getAadhaarKycStatus() != null ? kyc.getAadhaarKycStatus().name() : null,
                    Boolean.TRUE.equals(kyc.getZeroDepositEligible()),
                    kyc.getVerifiedAt(),
                    kyc.getCollegeIdUrl(),
                    kyc.getDlPhotoUrl()
            );
        }

        Set<String> roles = user.getRoles() != null ? 
                user.getRoles().stream().map(Role::name).collect(Collectors.toSet()) : 
                Set.of();

        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getPhone(),
                user.getFullName(),
                user.getDob(),
                user.getCityHub(),
                user.getAddress(),
                user.getEmergencyContact(),
                user.getAvatarUrl(),
                roles,
                kycInfo,
                user.getCreatedAt()
        );
    }
}
