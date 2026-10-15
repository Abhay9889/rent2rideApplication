package com.renteridee.service;

import com.renteridee.config.JwtProperties;
import com.renteridee.dto.auth.*;
import com.renteridee.entity.KycVerification;
import com.renteridee.entity.OwnerEmail;
import com.renteridee.entity.User;
import com.renteridee.enums.AadhaarKycStatus;
import com.renteridee.enums.LicenseStatus;
import com.renteridee.enums.Role;
import com.renteridee.exception.DuplicateResourceException;
import com.renteridee.exception.InvalidOtpException;
import com.renteridee.exception.RateLimitExceededException;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.KycVerificationRepository;
import com.renteridee.repository.OwnerEmailRepository;
import com.renteridee.repository.UserRepository;
import com.renteridee.security.JwtTokenProvider;
import com.renteridee.security.RateLimiterService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final KycVerificationRepository kycVerificationRepository;
    private final OtpService otpService;
    private final JwtTokenProvider tokenProvider;
    private final JwtProperties jwtProperties;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiterService rateLimiterService;
    private final OwnerEmailRepository ownerEmailRepository;

    public AuthService(UserRepository userRepository, KycVerificationRepository kycVerificationRepository,
                       OtpService otpService, JwtTokenProvider tokenProvider,
                       JwtProperties jwtProperties, PasswordEncoder passwordEncoder,
                       RateLimiterService rateLimiterService, OwnerEmailRepository ownerEmailRepository) {
        this.userRepository = userRepository;
        this.kycVerificationRepository = kycVerificationRepository;
        this.otpService = otpService;
        this.tokenProvider = tokenProvider;
        this.jwtProperties = jwtProperties;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiterService = rateLimiterService;
        this.ownerEmailRepository = ownerEmailRepository;
    }

    public void sendOtp(OtpSendRequest req, String clientIp) {
        // Rate limiting: 3 per 10 min (600s) per phone AND per IP
        if (!rateLimiterService.isAllowed("otp:ip:" + clientIp, 3, 600)) {
            throw new RateLimitExceededException("Too many requests from this IP. Please try again later.");
        }
        if (!rateLimiterService.isAllowed("otp:phone:" + req.phone(), 3, 600)) {
            throw new RateLimitExceededException("Too many OTP requests for this phone number. Please try again later.");
        }

        String otp = otpService.generateOtp();
        otpService.storeOtp(req.phone(), otp);
        otpService.sendOtp(req.phone(), otp);
    }

    public AuthResponse verifyOtp(OtpVerifyRequest req) {
        if (!otpService.verifyOtp(req.phone(), req.otp())) {
            throw new InvalidOtpException("Invalid or expired OTP");
        }

        boolean isNew = !userRepository.existsByPhone(req.phone());

        User user = userRepository.findByPhone(req.phone()).orElseGet(() -> {
            User newUser = new User();
            newUser.setPhone(req.phone());
            newUser.setFullName("Rider " + req.phone().substring(Math.max(0, req.phone().length() - 4)));
            newUser.setRoles(new HashSet<>(Collections.singletonList(Role.ROLE_RIDER)));
            newUser.setIsActive(true);
            return userRepository.save(newUser);
        });

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new DisabledException("Account is disabled");
        }

        return buildAuthResponse(user, isNew);
    }

    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new DisabledException("Account is disabled");
        }

        return buildAuthResponse(user, false);
    }

    /**
     * Passwordless login for fleet owners. The email MUST exist in the
     * developer-managed owner_emails registry (only the developer can add
     * entries there). Registered owners authenticate with just their email;
     * everyone else gets the same rejection as a wrong password.
     */
    public AuthResponse ownerLogin(OwnerLoginRequest req) {
        String email = req.email().trim().toLowerCase();

        OwnerEmail ownerEntry = ownerEmailRepository.findByEmailIgnoreCase(email)
                .filter(OwnerEmail::getIsActive)
                .orElseThrow(() -> new BadCredentialsException(
                        "This email is not a registered fleet owner. Use email and password login."));

        User user = userRepository.findByEmail(email).orElseGet(() -> {
            // First login of a registered owner: provision the account automatically.
            User newUser = new User();
            newUser.setEmail(email);
            newUser.setFullName(ownerEntry.getDisplayName() != null && !ownerEntry.getDisplayName().isBlank()
                    ? ownerEntry.getDisplayName()
                    : "Fleet Owner");
            newUser.setRoles(new HashSet<>(java.util.List.of(Role.ROLE_OWNER, Role.ROLE_RIDER)));
            newUser.setIsActive(true);
            return userRepository.save(newUser);
        });

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new DisabledException("Account is disabled");
        }

        if (user.getRoles() == null) {
            user.setRoles(new HashSet<>(java.util.List.of(Role.ROLE_OWNER)));
        } else if (!user.getRoles().contains(Role.ROLE_OWNER)) {
            user.getRoles().add(Role.ROLE_OWNER);
            user = userRepository.save(user);
        }

        return buildAuthResponse(user, false);
    }

    public AuthResponse signup(SignupRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email is already in use");
        }
        if (userRepository.existsByPhone(req.phone())) {
            throw new DuplicateResourceException("Phone number is already in use");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone().trim());
        user.setRoles(new HashSet<>(Collections.singletonList(Role.ROLE_RIDER)));
        user.setIsActive(true);

        User savedUser = userRepository.save(user);

        if (req.licenseNumber() != null && !req.licenseNumber().trim().isEmpty()) {
            KycVerification kyc = new KycVerification();
            kyc.setUser(savedUser);
            kyc.setLicenseNumber(req.licenseNumber());
            kyc.setLicenseStatus(LicenseStatus.PENDING);
            kyc.setAadhaarKycStatus(AadhaarKycStatus.PENDING);
            kycVerificationRepository.save(kyc);
            
            savedUser.setKycVerification(kyc);
        }

        return buildAuthResponse(savedUser, true);
    }

    public AuthResponse socialLogin(SocialLoginRequest req) {
        String email = req.email().trim().toLowerCase();
        Optional<User> existingUserOpt = userRepository.findByEmail(email);

        if (existingUserOpt.isPresent()) {
            User user = existingUserOpt.get();
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                throw new DisabledException("Account is disabled");
            }
            boolean updated = false;
            // Store or update avatarUrl in database
            if (req.avatarUrl() != null && !req.avatarUrl().isBlank() && 
                (user.getAvatarUrl() == null || user.getAvatarUrl().isBlank())) {
                user.setAvatarUrl(req.avatarUrl().trim());
                updated = true;
            }
            if ((user.getFullName() == null || user.getFullName().isBlank()) && 
                req.fullName() != null && !req.fullName().isBlank()) {
                user.setFullName(req.fullName().trim());
                updated = true;
            }
            if (updated) {
                user = userRepository.save(user);
            }
            return buildAuthResponse(user, false);
        } else {
            // New user registration via Google/GitHub
            User newUser = new User();
            newUser.setEmail(email);
            newUser.setFullName(req.fullName() != null && !req.fullName().isBlank() ? req.fullName().trim() : email.split("@")[0]);
            newUser.setAvatarUrl(req.avatarUrl() != null && !req.avatarUrl().isBlank() ? req.avatarUrl().trim() : null);
            
            if (req.phone() != null && !req.phone().isBlank() && !userRepository.existsByPhone(req.phone().trim())) {
                newUser.setPhone(req.phone().trim());
            }

            newUser.setRoles(new HashSet<>(Collections.singletonList(Role.ROLE_RIDER)));
            newUser.setIsActive(true);
            User savedUser = userRepository.save(newUser);

            // Seed default approved KYC for verified social login
            KycVerification kyc = new KycVerification();
            kyc.setUser(savedUser);
            kyc.setLicenseStatus(LicenseStatus.APPROVED);
            kyc.setAadhaarKycStatus(AadhaarKycStatus.VERIFIED);
            kyc.setZeroDepositEligible(true);
            kycVerificationRepository.save(kyc);
            savedUser.setKycVerification(kyc);

            return buildAuthResponse(savedUser, true);
        }
    }

    public AuthResponse refreshToken(RefreshTokenRequest req) {
        if (!tokenProvider.validateToken(req.refreshToken())) {
            throw new BadCredentialsException("Invalid refresh token");
        }

        UUID userId = tokenProvider.getUserIdFromToken(req.refreshToken());
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new DisabledException("Account is disabled");
        }

        return buildAuthResponse(user, false);
    }

    private AuthResponse buildAuthResponse(User user, boolean isNewUser) {
        // Auto-promote registered fleet owners: the developer maintains the
        // owner_emails registry; when that email signs in it gets ROLE_OWNER.
        if (StringUtils.hasText(user.getEmail())
                && user.getRoles() != null
                && !user.getRoles().contains(Role.ROLE_OWNER)
                && ownerEmailRepository != null
                && ownerEmailRepository.existsByEmailIgnoreCase(user.getEmail().trim())) {
            user.getRoles().add(Role.ROLE_OWNER);
            user = userRepository.save(user);
        }

        String accessToken = tokenProvider.generateAccessToken(user);
        String refreshToken = tokenProvider.generateRefreshToken(user);
        
        boolean kycVerified = false;
        if (user.getKycVerification() != null) {
            KycVerification kyc = user.getKycVerification();
            kycVerified = (kyc.getLicenseStatus() == LicenseStatus.APPROVED && 
                           kyc.getAadhaarKycStatus() == AadhaarKycStatus.VERIFIED);
        }

        Set<String> rolesStr = user.getRoles().stream()
                .map(Enum::name)
                .collect(Collectors.toSet());

        UserSummary summary = new UserSummary(
                user.getId(),
                user.getEmail(),
                user.getPhone(),
                user.getFullName(),
                user.getAvatarUrl(),
                rolesStr,
                kycVerified
        );

        return new AuthResponse(accessToken, refreshToken, jwtProperties.getAccessTokenExpiry(), summary, isNewUser);
    }
}
