-- V9__vehicle_listing_details.sql
-- Owner "Add Vehicle" flow: listing description and extra spec columns.
-- Idempotent: safe to re-run on databases where the columns already exist.

ALTER TABLE vehicles
    ADD COLUMN IF NOT EXISTS description TEXT,
    ADD COLUMN IF NOT EXISTS fuel_type VARCHAR(30),
    ADD COLUMN IF NOT EXISTS mileage VARCHAR(30);
