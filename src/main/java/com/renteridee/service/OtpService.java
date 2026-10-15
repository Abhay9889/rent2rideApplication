package com.renteridee.service;

import com.renteridee.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private final StringRedisTemplate redisTemplate;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * In-memory fallback used when Redis is unreachable, so OTP login keeps
     * working in local/dev environments (Redis is strongly recommended in
     * production for multi-instance deployments).
     */
    private record MemoryOtp(String hash, long expiresAtMillis) {}
    private final Map<String, MemoryOtp> memoryStore = new ConcurrentHashMap<>();

    public OtpService(StringRedisTemplate redisTemplate, PasswordEncoder passwordEncoder, AppProperties appProperties) {
        this.redisTemplate = redisTemplate;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
    }

    public String generateOtp() {
        int length = appProperties.getOtp().getLength();
        if (length <= 0) length = 6;

        StringBuilder otp = new StringBuilder();
        for (int i = 0; i < length; i++) {
            otp.append(secureRandom.nextInt(10));
        }
        return otp.toString();
    }

    public void storeOtp(String phone, String otp) {
        String key = "otp:" + phone;
        String hashedOtp = passwordEncoder.encode(otp);
        try {
            redisTemplate.opsForValue().set(key, hashedOtp, Duration.ofSeconds(appProperties.getOtp().getExpirySeconds()));
        } catch (Exception e) {
            log.warn("Redis unavailable ({}), storing OTP in memory for {}", e.getMessage(), phone);
            memoryStore.put(key, new MemoryOtp(hashedOtp,
                    System.currentTimeMillis() + appProperties.getOtp().getExpirySeconds() * 1000L));
        }
    }

    public boolean verifyOtp(String phone, String rawOtp) {
        String key = "otp:" + phone;
        String hashedOtp = null;
        try {
            hashedOtp = redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("Redis unavailable ({}), verifying OTP against in-memory store for {}", e.getMessage(), phone);
        }

        if (hashedOtp == null) {
            MemoryOtp fallback = memoryStore.get(key);
            if (fallback != null) {
                if (System.currentTimeMillis() > fallback.expiresAtMillis()) {
                    memoryStore.remove(key);
                    return false;
                }
                hashedOtp = fallback.hash();
            }
        }

        if (hashedOtp != null && passwordEncoder.matches(rawOtp, hashedOtp)) {
            try {
                redisTemplate.delete(key);
            } catch (Exception ignored) {
            }
            memoryStore.remove(key);
            return true;
        }
        return false;
    }

    public void sendOtp(String phone, String otp) {
        // In production, this would integrate with an SMS provider like Twilio or AWS SNS
        log.info("==========================================");
        log.info("DEMO MODE: Sending OTP {} to phone {}", otp, phone);
        log.info("==========================================");
    }
}
