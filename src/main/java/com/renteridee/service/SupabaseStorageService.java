
package com.renteridee.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class SupabaseStorageService {

    @Value("${supabase.url}")
    private String supabaseUrl;

    /**
     * This property may contain either:
     * 1. A new Supabase secret key beginning with sb_secret_
     * 2. A legacy service_role JWT beginning with eyJ
     *
     * Keep this credential on the backend only.
     */
    @Value("${supabase.service-role-key}")
    private String serviceRoleKey;

    @Value("${supabase.storage.bucket}")
    private String bucketName;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Checks whether the required Supabase Storage settings are configured.
     */
    public boolean isConfigured() {
        return hasText(supabaseUrl)
                && hasText(serviceRoleKey)
                && hasText(bucketName);
    }

    /**
     * Uploads a file to Supabase Storage and returns its public URL.
     *
     * The target bucket must exist. For this implementation, the bucket
     * is expected to be configured for public object URLs.
     */
    public String uploadFile(MultipartFile file, String filePath) {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "File storage is not configured. Verify SUPABASE_URL, "
                    + "SUPABASE_SERVICE_ROLE_KEY and SUPABASE_STORAGE_BUCKET "
                    + "in the backend environment."
            );
        }

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "The uploaded file is empty or missing."
            );
        }

        if (!hasText(filePath)) {
            throw new IllegalArgumentException(
                    "The storage file path is missing."
            );
        }

        String baseUrl = normalizeBaseUrl();
        String url = baseUrl
                + "/storage/v1/object/"
                + bucketName.trim()
                + "/"
                + filePath.replace("\\", "/").replaceAll("^/+", "");

        HttpHeaders headers = createStorageHeaders();

        String contentType = hasText(file.getContentType())
                ? file.getContentType()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        headers.setContentType(MediaType.parseMediaType(contentType));
        headers.set("x-upsert", "true");

        try {
            HttpEntity<byte[]> requestEntity = new HttpEntity<>(
                    file.getBytes(),
                    headers
            );

            ResponseEntity<String> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    requestEntity,
                    String.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                return baseUrl
                        + "/storage/v1/object/public/"
                        + bucketName.trim()
                        + "/"
                        + filePath.replace("\\", "/").replaceAll("^/+", "");
            }

            throw new IllegalStateException(
                    "Supabase Storage returned HTTP "
                    + response.getStatusCode().value()
            );

        } catch (HttpStatusCodeException e) {
            String responseBody = e.getResponseBodyAsString();

            throw new RuntimeException(
                    "Supabase Storage upload failed with HTTP "
                    + e.getStatusCode().value()
                    + ". Response: "
                    + safeResponseMessage(responseBody),
                    e
            );

        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to upload file to Supabase Storage: "
                    + e.getMessage(),
                    e
            );
        }
    }

    /**
     * Builds authentication headers compatible with both Supabase key types.
     *
     * New sb_secret_ keys:
     *   Use the apikey header only.
     *
     * Legacy service_role JWTs:
     *   Use apikey and Authorization: Bearer.
     */
    private HttpHeaders createStorageHeaders() {
        HttpHeaders headers = new HttpHeaders();

        String key = serviceRoleKey == null
                ? ""
                : serviceRoleKey.trim();

        headers.set("apikey", key);

        // A legacy service_role key is a JWT.
        // Do not send a new sb_secret_ key as a Bearer token.
        if (key.startsWith("eyJ")) {
            headers.setBearerAuth(key);
        }

        return headers;
    }

    /**
     * Normalizes the Supabase project URL.
     */
    private String normalizeBaseUrl() {
        return supabaseUrl.trim().replaceAll("/+$", "");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * Limits diagnostic output so unexpected responses do not flood logs.
     */
    private String safeResponseMessage(String responseBody) {
        if (!hasText(responseBody)) {
            return "No response body returned by Supabase.";
        }

        return responseBody.length() > 500
                ? responseBody.substring(0, 500)
                : responseBody;
    }

    /**
     * Best-effort object deletion.
     * Failures remain non-fatal, preserving existing behavior.
     */
    public void deleteFile(String filePath) {
        if (!isConfigured() || !hasText(filePath)) {
            return;
        }

        String url = normalizeBaseUrl()
                + "/storage/v1/object/"
                + bucketName.trim()
                + "/"
                + filePath.replace("\\", "/").replaceAll("^/+", "");

        try {
            HttpEntity<Void> requestEntity = new HttpEntity<>(
                    createStorageHeaders()
            );

            restTemplate.exchange(
                    url,
                    HttpMethod.DELETE,
                    requestEntity,
                    String.class
            );

        } catch (Exception ignored) {
            // Best-effort cleanup; do not interrupt the caller.
        }
    }
}
