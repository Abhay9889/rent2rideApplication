package com.renteridee.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import lombok.Data;

@Configuration
@ConfigurationProperties(prefix = "app.jwt")
@Data
public class JwtProperties {
    private String secret = "defaultSecretKeyThatIsAtLeast32BytesLongSoItIsSecureForHmacSha256";
    private long accessTokenExpiry = 3600000; // 1 hour
    private long refreshTokenExpiry = 604800000; // 7 days
}
