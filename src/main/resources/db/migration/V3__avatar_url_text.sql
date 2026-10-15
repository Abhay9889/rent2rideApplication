-- V3__avatar_url_text.sql
-- Allow unrestricted avatar URL length to store external OAuth profile picture URLs
ALTER TABLE users ALTER COLUMN avatar_url TYPE TEXT;
