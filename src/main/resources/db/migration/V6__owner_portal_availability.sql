-- V6__owner_portal_availability.sql
-- Owner management (developer-only email registry), per-vehicle stock,
-- owner time-window unavailability (blackouts) and LPU single-location setup.

-- 1. Owner email registry: only the DEVELOPER inserts rows here.
CREATE TABLE owner_emails (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(150) NOT NULL UNIQUE,
    display_name VARCHAR(100),
    note VARCHAR(255),
    is_active BOOLEAN DEFAULT true,
    added_by VARCHAR(150),
    created_at TIMESTAMP DEFAULT NOW()
);

-- 2. Vehicle ownership + inventory columns
ALTER TABLE vehicles
    ADD COLUMN IF NOT EXISTS owner_email VARCHAR(150),
    ADD COLUMN IF NOT EXISTS stock_count INT DEFAULT 1,
    ADD COLUMN IF NOT EXISTS location VARCHAR(60) DEFAULT 'LPU';

-- 3. Owner-defined unavailability windows (out of service for a date/time range)
CREATE TABLE vehicle_blackouts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
    starts_at TIMESTAMP NOT NULL,
    ends_at TIMESTAMP NOT NULL,
    reason VARCHAR(255),
    created_at TIMESTAMP DEFAULT NOW(),
    CONSTRAINT blackout_range_valid CHECK (ends_at > starts_at)
);

CREATE INDEX idx_vehicle_blackouts_vehicle ON vehicle_blackouts(vehicle_id);
CREATE INDEX idx_owner_emails_email ON owner_emails(email);

-- 4. Assign every seeded vehicle to the default owner and LPU location
UPDATE vehicles SET owner_email = 'owner@renteridee.in', location = 'LPU', stock_count = 1
WHERE owner_email IS NULL;

-- 5. Developer + owner accounts (password: ChangeMe@123 — BCrypt cost 12)
--    developer@renteridee.in  -> ROLE_DEVELOPER (can register owner emails)
--    owner@renteridee.in      -> ROLE_OWNER     (fleet owner portal)
INSERT INTO users (id, email, phone, password_hash, full_name, city_hub, is_active)
VALUES
  ('a0000000-0000-0000-0000-000000000001', 'developer@renteridee.in', '9000000001',
   '$2a$12$fws9QVBefllzEN9IfliYhe0985fSIcx2ElkthdpuYiyttms1Bx6FC', 'Platform Developer', 'LPU', true),
  ('a0000000-0000-0000-0000-000000000002', 'owner@renteridee.in', '9000000002',
   '$2a$12$fws9QVBefllzEN9IfliYhe0985fSIcx2ElkthdpuYiyttms1Bx6FC', 'Fleet Owner', 'LPU', true)
ON CONFLICT (email) DO NOTHING;

INSERT INTO user_roles (user_id, role) VALUES
  ('a0000000-0000-0000-0000-000000000001', 'ROLE_DEVELOPER'),
  ('a0000000-0000-0000-0000-000000000001', 'ROLE_ADMIN'),
  ('a0000000-0000-0000-0000-000000000002', 'ROLE_OWNER'),
  ('a0000000-0000-0000-0000-000000000002', 'ROLE_RIDER')
ON CONFLICT DO NOTHING;

-- 6. Register the default fleet owner in the developer-managed registry
INSERT INTO owner_emails (email, display_name, note, is_active, added_by)
VALUES ('owner@renteridee.in', 'Fleet Owner', 'Default seeded owner', true, 'developer@renteridee.in')
ON CONFLICT (email) DO NOTHING;
