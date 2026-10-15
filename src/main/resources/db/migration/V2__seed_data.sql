-- V2__seed_data.sql

-- 1. Insert Brands
INSERT INTO brands (id, name, type, logo_url, tagline, brand_color, default_coupon) VALUES
('honda', 'Honda', 'BIKE', 'https://assets.renteridee.com/brands/honda.svg', 'The Power of Dreams', '#E40521', 'HONDARIDE'),
('royal-enfield', 'Royal Enfield', 'BIKE', 'https://assets.renteridee.com/brands/royal-enfield.svg', 'Pure Motorcycling', '#D4AF37', 'BULLET350'),
('tvs', 'TVS Motor', 'BIKE', 'https://assets.renteridee.com/brands/tvs.svg', 'Track to Road Engineering', '#004B87', 'APACHERIDE'),
('mahindra', 'Mahindra & Mahindra', 'CAR', 'https://assets.renteridee.com/brands/mahindra.svg', 'Explore the Impossible', '#E31B23', 'THAR4X4'),
('hyundai', 'Hyundai', 'CAR', 'https://assets.renteridee.com/brands/hyundai.svg', 'New Thinking, New Possibilities', '#002C6C', 'CRETA500');

-- 2. Insert Vehicles
INSERT INTO vehicles (id, brand_id, model, type, category, engine_capacity, transmission, seats, price_per_day, image_url, is_available) VALUES
('11111111-1111-1111-1111-111111111111', 'honda', 'H''ness CB350 RS', 'BIKE', 'CRUISER', '348 cc', 'Manual', 2, 1499.00, 'https://assets.renteridee.com/vehicles/honda-cb350rs.png', true),
('22222222-2222-2222-2222-222222222222', 'royal-enfield', 'Hunter 350 Dapper', 'BIKE', 'SCRAMBLER', '349 cc', 'Manual', 2, 1299.00, 'https://assets.renteridee.com/vehicles/re-hunter350.png', true),
('33333333-3333-3333-3333-333333333333', 'tvs', 'Apache RTR 310 BTO', 'BIKE', 'SPORT', '312.2 cc', 'Manual', 2, 1799.00, 'https://assets.renteridee.com/vehicles/tvs-apache-rtr310.png', true),
('44444444-4444-4444-4444-444444444444', 'mahindra', 'Thar 4x4 Hard Top', 'CAR', 'SUV', '2184 cc mStallion', 'Automatic', 4, 3899.00, 'https://assets.renteridee.com/vehicles/mahindra-thar.png', true),
('55555555-5555-5555-5555-555555555555', 'hyundai', 'Creta SX (O) Turbo', 'CAR', 'SUV', '1482 cc Turbo', 'Automatic', 5, 2899.00, 'https://assets.renteridee.com/vehicles/hyundai-creta.png', true);

-- 3. Insert Vehicle Colors
INSERT INTO vehicle_colors (vehicle_id, color_name, hex_code) VALUES
('11111111-1111-1111-1111-111111111111', 'Precious Red Metallic', '#8B0000'),
('11111111-1111-1111-1111-111111111111', 'Radiant Red with Matte Black', '#2A2A2A'),
('11111111-1111-1111-1111-111111111111', 'Athletic Blue Metallic', '#0F4C81'),

('22222222-2222-2222-2222-222222222222', 'Dapper Ash', '#4A4A4A'),
('22222222-2222-2222-2222-222222222222', 'Rebel Blue', '#1A73E8'),
('22222222-2222-2222-2222-222222222222', 'Rebel Red', '#C2185B'),

('33333333-3333-3333-3333-333333333333', 'Arsenal Yellow', '#FFD700'),
('33333333-3333-3333-3333-333333333333', 'Fury Red', '#E50914'),
('33333333-3333-3333-3333-333333333333', 'Sepang Blue', '#0D47A1'),

('44444444-4444-4444-4444-444444444444', 'Stealth Black', '#111111'),
('44444444-4444-4444-4444-444444444444', 'Red Rage', '#B71C1C'),
('44444444-4444-4444-4444-444444444444', 'Deep Forest', '#1B382B'),

('55555555-5555-5555-5555-555555555555', 'Abyss Black Pearl', '#0A0A0A'),
('55555555-5555-5555-5555-555555555555', 'Ranger Khaki', '#5A6351'),
('55555555-5555-5555-5555-555555555555', 'Atlas White', '#F5F5F5');

-- 4. Insert Promotional Offers
INSERT INTO offers (code, discount_type, discount_value, min_duration_days, category_restriction, valid_till, usage_limit, current_usage, is_active) VALUES
('FIRST500', 'FLAT', 500.00, 2, 'ALL', '2028-12-31', 10000, 0, true),
('HONDARIDE', 'PERCENTAGE', 15.00, 1, 'BIKES', '2028-12-31', 5000, 0, true),
('WEEKEND25', 'PERCENTAGE', 25.00, 3, 'ALL', '2028-12-31', 2000, 0, true),
('THAR4X4', 'FLAT', 1000.00, 2, 'CARS', '2028-12-31', 1000, 0, true);
