-- V4__hourly_rental_and_extensions.sql
-- Add support for hourly rental durations and booking time extensions

ALTER TABLE vehicles ADD COLUMN IF NOT EXISTS price_per_hour DECIMAL(10,2);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS rental_type VARCHAR(20) DEFAULT 'DAILY';
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS duration_hours INT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS extension_hours INT DEFAULT 0;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS extended_at TIMESTAMP;

-- Populate default hourly price for vehicles (approx 1/6th of daily price or minimum rate)
UPDATE vehicles 
SET price_per_hour = CASE 
    WHEN type = 'BIKE' AND category = 'SCOOTER' THEN 90.00
    WHEN type = 'BIKE' THEN 130.00
    WHEN type = 'CAR' THEN 380.00
    ELSE 150.00
END
WHERE price_per_hour IS NULL;
