package com.renteridee.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Verifies social sign-in identities against the provider before a session is
 * issued. The frontend obtains a provider access token (Google Identity
 * Services / GitHub OAuth) and posts it to /auth/social-login; this service
 * exchanges it with the provider and returns the verified profile. Fields sent
 * directly by the client (email, name, avatar) are never trusted on their own —
 * otherwise anyone could log in as any email address.
 */
@Service
public class SocialIdentityVerifier {

    public record SocialUser(String provider, String providerId, String email,
                             String fullName, String avatarUrl) {}

    private static final Logger log = LoggerFactory.getLogger(SocialIdentityVerifier.class);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SocialUser verify(String provider, String providerToken) {
        if (!StringUtils.hasText(providerToken)) {
            throw new BadCredentialsException(
                    "Missing provider token — sign in through the " + provider + " popup instead of the form.");
        }
        return switch (provider == null ? "" : provider.trim().toLowerCase()) {
            case "google" -> verifyGoogle(providerToken.trim());
            case "github" -> verifyGithub(providerToken.trim());
            default -> throw new BadCredentialsException("Unsupported social provider: " + provider);
        };
    }

    /** Exchanges a Google access token for the verified profile via the OIDC userinfo endpoint. */
    private SocialUser verifyGoogle(String accessToken) {
        JsonNode body = callBearer("https://openidconnect.googleapis.com/v1/userinfo", accessToken, "Google");
        String email = body.path("email").asText("");
        if (!StringUtils.hasText(email)) {
            throw new BadCredentialsException("Google account did not share an email address.");
        }
        if (body.path("email_verified").asBoolean(false)) {
            return new SocialUser("google", body.path("sub").asText(""), email,
                    body.path("name").asText(null), body.path("picture").asText(null));
        }
        // Unverified Google emails must not become accounts
        throw new BadCredentialsException("Your Google account email is not verified yet.");
    }

    /** Exchanges a GitHub access token for the verified profile via the GitHub API. */
    private SocialUser verifyGithub(String accessToken) {
        JsonNode body = callBearer("https://api.github.com/user", accessToken, "GitHub");
        String login = body.path("login").asText("");
        String email = body.path("email").asText("");
        String name = body.path("name").asText(null);
        String avatar = body.path("avatar_url").asText(null);

        if (!StringUtils.hasText(email)) {
            // Public profile email is often null — ask for the verified primary email
            JsonNode emails = callBearer("https://api.github.com/user/emails", accessToken, "GitHub");
            for (JsonNode e : emails) {
                if (e.path("primary").asBoolean(false) && e.path("verified").asBoolean(false)) {
                    email = e.path("email").asText("");
                    break;
                }
            }
        }
        if (!StringUtils.hasText(email)) {
            throw new BadCredentialsException(
                    "Your GitHub account has no verified email — add one on github.com and retry.");
        }
        return new SocialUser("github", login, email, StringUtils.hasText(name) ? name : login, avatar);
    }

    private JsonNode callBearer(String url, String accessToken, String providerName) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Accept", "application/json")
                    .header("User-Agent", "renteridee-backend")
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.info("{} identity verification returned HTTP {}", providerName, response.statusCode());
                throw new BadCredentialsException(
                        providerName + " sign-in could not be verified — the session expired, please try again.");
            }
            return objectMapper.readTree(response.body());
        } catch (BadCredentialsException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to verify {} identity", providerName, e);
            throw new BadCredentialsException(
                    providerName + " sign-in is temporarily unavailable, please try again.");
        }
    }
}
