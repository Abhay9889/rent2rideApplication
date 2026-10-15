-- V1__init_schema.sql

-- Enable pgcrypto for uuid generation if needed (PostgreSQL 13+ supports gen_random_uuid() natively)
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Users Table
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(150) UNIQUE,
    phone VARCHAR(15) UNIQUE,
    password_hash VARCHAR(255),
    full_name VARCHAR(100),
    dob DATE,
    city_hub VARCHAR(50),
    address TEXT,
    emergency_contact VARCHAR(15),
    avatar_url VARCHAR(500),
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

-- 2. User Roles Table
CREATE TABLE user_roles (
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(30),
    PRIMARY KEY (user_id, role)
);

-- 3. KYC Verifications Table
CREATE TABLE kyc_verifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    license_number VARCHAR(30) UNIQUE,
    license_status VARCHAR(20) DEFAULT 'PENDING',
    allowed_vehicle_classes VARCHAR(50),
    aadhaar_masked VARCHAR(20),
    aadhaar_kyc_status VARCHAR(20) DEFAULT 'PENDING',
    zero_deposit_eligible BOOLEAN DEFAULT true,
    verified_at TIMESTAMP,
    verified_by VARCHAR(50)
);

-- 4. Brands Table
CREATE TABLE brands (
    id VARCHAR(50) PRIMARY KEY, -- slug
    name VARCHAR(100) NOT NULL,
    type VARCHAR(10),
    logo_url VARCHAR(500),
    tagline VARCHAR(255),
    brand_color VARCHAR(10),
    default_coupon VARCHAR(30)
);

-- 5. Vehicles Table
CREATE TABLE vehicles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    brand_id VARCHAR(50) REFERENCES brands(id) ON DELETE SET NULL,
    model VARCHAR(100) NOT NULL,
    type VARCHAR(10),
    category VARCHAR(30),
    engine_capacity VARCHAR(20),
    transmission VARCHAR(20),
    seats INT,
    price_per_day DECIMAL(10,2),
    image_url VARCHAR(500),
    is_available BOOLEAN DEFAULT true
);

-- 6. Vehicle Colors Table
CREATE TABLE vehicle_colors (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID REFERENCES vehicles(id) ON DELETE CASCADE,
    color_name VARCHAR(50),
    hex_code VARCHAR(10)
);

-- 7. Bookings Table
CREATE TABLE bookings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_reference VARCHAR(30) UNIQUE NOT NULL,
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    vehicle_id UUID REFERENCES vehicles(id) ON DELETE RESTRICT,
    selected_color VARCHAR(50),
    pickup_hub VARCHAR(50),
    start_date DATE,
    end_date DATE,
    duration_days INT,
    base_tariff DECIMAL(10,2),
    helmet_rsa_fee DECIMAL(10,2) DEFAULT 0,
    discount_amount DECIMAL(10,2) DEFAULT 0,
    gst_amount DECIMAL(10,2),
    total_amount DECIMAL(10,2),
    coupon_code VARCHAR(30),
    status VARCHAR(30) DEFAULT 'DRAFT',
    delivery_mode VARCHAR(20),
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

-- 8. Payment Transactions Table
CREATE TABLE payment_transactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transaction_ref VARCHAR(50) UNIQUE,
    booking_id UUID REFERENCES bookings(id) ON DELETE CASCADE,
    payment_method VARCHAR(30),
    amount DECIMAL(10,2),
    currency VARCHAR(5) DEFAULT 'INR',
    upi_vpa VARCHAR(100),
    npci_txn_id VARCHAR(100),
    status VARCHAR(20) DEFAULT 'INITIATED',
    qr_payload TEXT,
    webhook_payload JSONB,
    settled_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);

-- 9. Offers Table
CREATE TABLE offers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(30) UNIQUE NOT NULL,
    discount_type VARCHAR(20),
    discount_value DECIMAL(10,2),
    min_duration_days INT DEFAULT 1,
    category_restriction VARCHAR(10) DEFAULT 'ALL',
    valid_till DATE,
    usage_limit INT,
    current_usage INT DEFAULT 0,
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Indexes for performance
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_phone ON users(phone);
CREATE INDEX idx_bookings_user_id ON bookings(user_id);
CREATE INDEX idx_bookings_status ON bookings(status);
CREATE INDEX idx_vehicles_brand_id ON vehicles(brand_id);
CREATE INDEX idx_vehicles_type ON vehicles(type);
CREATE INDEX idx_offers_code ON offers(code);
