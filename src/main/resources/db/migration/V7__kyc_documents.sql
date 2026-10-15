-- V7__kyc_documents.sql
-- Riders upload their College ID image and Driving License photo during
-- digital KYC; files are stored in Supabase Storage and the public URLs are
-- kept on the KYC record.

ALTER TABLE kyc_verifications
    ADD COLUMN IF NOT EXISTS college_id_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS dl_photo_url VARCHAR(500);
