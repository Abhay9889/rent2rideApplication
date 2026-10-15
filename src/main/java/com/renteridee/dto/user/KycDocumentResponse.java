package com.renteridee.dto.user;

/** Result of uploading KYC documents (College ID image + DL photo) to Supabase. */
public record KycDocumentResponse(
        String collegeIdUrl,
        String dlPhotoUrl,
        String message
) {}
