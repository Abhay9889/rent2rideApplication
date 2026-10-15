package com.renteridee.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Uploads files (avatars, College ID images, DL photos) to Supabase Storage
 * via its REST API using the service_role key. Configure supabase.url,
 * supabase.service-role-key and supabase.storage.bucket in
 * application.properties (see ENV_SETUP.md).
 */
@Service
public class SupabaseStorageService {

    @Value("${supabase.url}")
    private String supabaseUrl;

    @Value("${supabase.service-role-key}")
    private String serviceRoleKey;

    @Value("${supabase.storage.bucket}")
    private String bucketName;

    private final RestTemplate restTemplate = new RestTemplate();

    /** True when Supabase Storage is configured and usable. */
    public boolean isConfigured() {
        return supabaseUrl != null && !supabaseUrl.isBlank()
                && serviceRoleKey != null && !serviceRoleKey.isBlank();
    }

    /**
     * Uploads the file and returns its public URL.
     * Throws IllegalStateException with a clear message when storage is not configured.
     */
    public String uploadFile(MultipartFile file, String filePath) {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "File storage is not configured. Set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY in the backend environment.");
        }
        String url = supabaseUrl + "/storage/v1/object/" + bucketName + "/" + filePath;

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + serviceRoleKey);
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
        headers.setContentType(MediaType.valueOf(contentType));

        try {
            HttpEntity<byte[]> requestEntity = new HttpEntity<>(file.getBytes(), headers);
            // x-upsert avoids a 409 when a rider re-uploads the same document path
            headers.set("x-upsert", "true");
            requestEntity = new HttpEntity<>(file.getBytes(), headers);
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, requestEntity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                // Returns the public URL of the uploaded file
                return supabaseUrl + "/storage/v1/object/public/" + bucketName + "/" + filePath;
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to upload file to Supabase Storage: " + e.getMessage(), e);
        }

        throw new RuntimeException("Supabase Storage rejected the upload (no successful response).");
    }

    /** Best-effort delete; failures are ignored so profile flows never break. */
    public void deleteFile(String filePath) {
        if (!isConfigured()) return;
        try {
            String url = supabaseUrl + "/storage/v1/object/" + bucketName + "/" + filePath;
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + serviceRoleKey);
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            restTemplate.exchange(url, HttpMethod.DELETE, entity, String.class);
        } catch (Exception ignored) {
        }
    }
}
