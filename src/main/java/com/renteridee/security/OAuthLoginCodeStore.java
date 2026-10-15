package com.renteridee.security;

import com.renteridee.dto.auth.AuthResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory, single-use OAuth exchange-code store.
 * Codes expire after 60 seconds and are removed when consumed.
 * This is suitable only for a single backend instance; use shared Redis storage
 * before scaling to multiple instances.
 */
@Component
public class OAuthLoginCodeStore {

    private static final long TTL_SECONDS = 60L;

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, Entry> codes = new ConcurrentHashMap<>();

    public String issue(AuthResponse authResponse) {
        purgeExpired();
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        codes.put(code, new Entry(authResponse, Instant.now().plusSeconds(TTL_SECONDS)));
        return code;
    }

    /** Returns null for a missing, expired, or already-consumed code. */
    public AuthResponse consume(String code) {
        if (!StringUtils.hasText(code)) {
            return null;
        }
        Entry entry = codes.remove(code);
        if (entry == null || !entry.expiresAt().isAfter(Instant.now())) {
            return null;
        }
        return entry.authResponse();
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        codes.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
    }

    private record Entry(AuthResponse authResponse, Instant expiresAt) {}
}
