package com.renteridee.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app")
@Data
public class AppProperties {
    private Cors cors = new Cors();
    private S3 s3 = new S3();
    private Otp otp = new Otp();
    private OAuth2 oauth2 = new OAuth2();

    @Data
    public static class Cors {
        private String allowedOrigins;
    }

    @Data
    public static class S3 {
        private String bucket;
        private String region;
        private String endpoint;
    }

    @Data
    public static class Otp {
        private int expirySeconds = 300;
        private int length = 6;
    }

    @Data
    public static class OAuth2 {
        // Frontend landing route after the backend finishes OAuth login.
        // Override in production using OAUTH2_REDIRECT_URI.
        private String redirectUri = "http://localhost:5173/oauth2/callback";
    }
}
