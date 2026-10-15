package com.renteridee.security;

import com.renteridee.config.AppProperties;
import com.renteridee.config.JwtProperties;
import com.renteridee.dto.auth.AuthResponse;
import com.renteridee.dto.auth.UserSummary;
import com.renteridee.entity.KycVerification;
import com.renteridee.entity.User;
import com.renteridee.enums.AadhaarKycStatus;
import com.renteridee.enums.LicenseStatus;
import com.renteridee.enums.Role;
import com.renteridee.repository.KycVerificationRepository;
import com.renteridee.repository.OwnerEmailRepository;
import com.renteridee.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Completes Google's server-side OAuth login.
 *
 * Tokens are never placed in the redirect URL. A short-lived, single-use code is
 * issued instead; the frontend must exchange it at POST /api/v1/auth/oauth2/exchange.
 */
@Component
public class OAuth2LoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(OAuth2LoginSuccessHandler.class);

    private final UserRepository userRepository;
    private final KycVerificationRepository kycVerificationRepository;
    private final OwnerEmailRepository ownerEmailRepository;
    private final JwtTokenProvider tokenProvider;
    private final JwtProperties jwtProperties;
    private final AppProperties appProperties;
    private final OAuthLoginCodeStore oauthLoginCodeStore;

    public OAuth2LoginSuccessHandler(
            UserRepository userRepository,
            KycVerificationRepository kycVerificationRepository,
            OwnerEmailRepository ownerEmailRepository,
            JwtTokenProvider tokenProvider,
            JwtProperties jwtProperties,
            AppProperties appProperties,
            OAuthLoginCodeStore oauthLoginCodeStore) {
        this.userRepository = userRepository;
        this.kycVerificationRepository = kycVerificationRepository;
        this.ownerEmailRepository = ownerEmailRepository;
        this.tokenProvider = tokenProvider;
        this.jwtProperties = jwtProperties;
        this.appProperties = appProperties;
        this.oauthLoginCodeStore = oauthLoginCodeStore;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {

        if (!(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            redirectWithError(request, response, "invalid_oauth_principal");
            return;
        }

        String email = oauth2User.getAttribute("email");
        String fullName = oauth2User.getAttribute("name");
        String avatarUrl = oauth2User.getAttribute("picture");
        Object emailVerifiedClaim = oauth2User.getAttribute("email_verified");
        boolean emailVerified = Boolean.TRUE.equals(emailVerifiedClaim)
                || "true".equalsIgnoreCase(String.valueOf(emailVerifiedClaim));

        if (!StringUtils.hasText(email)) {
            log.warn("Google OAuth login did not return an email address");
            redirectWithError(request, response, "no_email");
            return;
        }
        if (!emailVerified) {
            log.warn("Google OAuth login returned an unverified email claim");
            redirectWithError(request, response, "email_not_verified");
            return;
        }

        email = email.trim().toLowerCase();
        boolean isNewUser = false;
        User user = userRepository.findByEmail(email).orElse(null);

        if (user != null) {
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                redirectWithError(request, response, "account_disabled");
                return;
            }

            boolean updated = false;
            if (StringUtils.hasText(avatarUrl)
                    && (!StringUtils.hasText(user.getAvatarUrl()))) {
                user.setAvatarUrl(avatarUrl.trim());
                updated = true;
            }
            if (!StringUtils.hasText(user.getFullName()) && StringUtils.hasText(fullName)) {
                user.setFullName(fullName.trim());
                updated = true;
            }
            if (user.getRoles() == null) {
                user.setRoles(new HashSet<>(Collections.singletonList(Role.ROLE_RIDER)));
                updated = true;
            }
            if (updated) {
                user = userRepository.save(user);
            }
        } else {
            isNewUser = true;
            User newUser = new User();
            newUser.setEmail(email);
            newUser.setFullName(StringUtils.hasText(fullName) ? fullName.trim() : email.split("@")[0]);
            newUser.setAvatarUrl(StringUtils.hasText(avatarUrl) ? avatarUrl.trim() : null);
            newUser.setRoles(new HashSet<>(Collections.singletonList(Role.ROLE_RIDER)));
            newUser.setIsActive(true);
            user = userRepository.save(newUser);

            // Google verifies the identity/email, not a driving licence or Aadhaar.
            KycVerification kyc = new KycVerification();
            kyc.setUser(user);
            kyc.setLicenseStatus(LicenseStatus.PENDING);
            kyc.setAadhaarKycStatus(AadhaarKycStatus.PENDING);
            kyc.setZeroDepositEligible(false);
            kycVerificationRepository.save(kyc);
            user.setKycVerification(kyc);
        }

        // Promote only emails already registered by the application's owner registry.
        if (StringUtils.hasText(user.getEmail())
                && user.getRoles() != null
                && !user.getRoles().contains(Role.ROLE_OWNER)
                && ownerEmailRepository.existsByEmailIgnoreCase(user.getEmail().trim())) {
            user.getRoles().add(Role.ROLE_OWNER);
            user = userRepository.save(user);
        }

        String accessToken = tokenProvider.generateAccessToken(user);
        String refreshToken = tokenProvider.generateRefreshToken(user);

        boolean kycVerified = false;
        if (user.getKycVerification() != null) {
            KycVerification kyc = user.getKycVerification();
            kycVerified = kyc.getLicenseStatus() == LicenseStatus.APPROVED
                    && kyc.getAadhaarKycStatus() == AadhaarKycStatus.VERIFIED;
        }

        Set<String> roles = user.getRoles() == null
                ? Collections.emptySet()
                : user.getRoles().stream().map(Enum::name).collect(Collectors.toSet());

        UserSummary summary = new UserSummary(
                user.getId(),
                user.getEmail(),
                user.getPhone(),
                user.getFullName(),
                user.getAvatarUrl(),
                roles,
                kycVerified);

        AuthResponse authResponse = new AuthResponse(
                accessToken,
                refreshToken,
                jwtProperties.getAccessTokenExpiry(),
                summary,
                isNewUser);

        String code = oauthLoginCodeStore.issue(authResponse);
        String redirectUrl = UriComponentsBuilder
                .fromUriString(appProperties.getOauth2().getRedirectUri())
                .queryParam("code", code)
                .build()
                .encode()
                .toUriString();

        // Do not log email, tokens, or the one-time code.
        log.info("Google OAuth login completed; redirecting to the frontend callback");
        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }

    private void redirectWithError(HttpServletRequest request,
                                   HttpServletResponse response,
                                   String error) throws IOException {
        String redirectUrl = UriComponentsBuilder
                .fromUriString(appProperties.getOauth2().getRedirectUri())
                .queryParam("error", error)
                .build()
                .encode()
                .toUriString();
        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }
}
