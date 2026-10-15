package com.renteridee.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Legacy S3 storage helper. AWS is disabled by default (see S3Config) — when
 * no S3 endpoint is configured, calls fail fast with a clear message and the
 * Supabase storage path is used instead.
 */
@Service
public class S3Service {

    private final ObjectProvider<S3Client> s3ClientProvider;

    @Value("${app.s3.bucket:renteridee-assets}")
    private String bucketName;

    @Value("${app.s3.endpoint:}")
    private String endpoint;

    @Value("${app.s3.region:ap-south-1}")
    private String region;

    public S3Service(ObjectProvider<S3Client> s3ClientProvider) {
        this.s3ClientProvider = s3ClientProvider;
    }

    public boolean isConfigured() {
        return s3ClientProvider.getIfAvailable() != null;
    }

    public String uploadFile(String key, byte[] content, String contentType) {
        S3Client client = s3ClientProvider.getIfAvailable();
        if (client == null) {
            throw new IllegalStateException(
                    "S3 storage is not configured. Set SUPABASE_URL / SUPABASE_SERVICE_ROLE_KEY to store files in Supabase.");
        }
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .build();

        client.putObject(putObjectRequest, RequestBody.fromBytes(content));
        return getPublicUrl(key);
    }

    public void deleteFile(String key) {
        S3Client client = s3ClientProvider.getIfAvailable();
        if (client == null) {
            return;
        }
        DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();
        client.deleteObject(deleteObjectRequest);
    }

    public String getPublicUrl(String key) {
        if (endpoint != null && !endpoint.isEmpty()) {
            return endpoint + "/" + bucketName + "/" + key;
        }
        return "https://" + bucketName + ".s3." + region + ".amazonaws.com/" + key;
    }
}
