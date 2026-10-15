package com.renteridee.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import lombok.Data;

@Configuration
@ConfigurationProperties(prefix = "app")
@Data
public class AppProperties {
    private Cors cors = new Cors();
    private S3 s3 = new S3();
    private Otp otp = new Otp();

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
}
