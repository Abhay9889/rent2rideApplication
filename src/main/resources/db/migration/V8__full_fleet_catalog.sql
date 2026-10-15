-- V8__full_fleet_catalog.sql
-- Aligns the database fleet with the frontend catalog (16 vehicles, 9 brands)
-- so every brand filter and model card in the portal has live data behind it.
-- Images point at the frontend's bundled /imges/* assets, so they always load.

-- 1. Brands used by the portal (logos are bundled in the frontend)
INSERT INTO brands (id, name, type, logo_url, tagline, brand_color, default_coupon) VALUES
('jawa', 'Jawa', 'BIKE', '/imges/jawa_logo.png', 'A Timeless Classic', '#F59E0B', 'CLASSIC15'),
('yezdi', 'Yezdi', 'BIKE', '/imges/yezdi_logo.png', 'Adventure Nomad', '#F97316', 'YEZDI25'),
('suzuki', 'Suzuki', 'CAR', '/imges/suzuki_logo.avif', 'Refined Reliability', '#2563EB', 'SWIFT20'),
('kia', 'Kia', 'CAR', '/imges/kia_logo.png', 'Futuristic Mobility', '#6366F1', 'SELTOS15'),
('tata', 'Tata', 'CAR', '/imges/tata_logo.png', '5-Star Safety Standard', '#0284C7', 'NEXONSAFE')
ON CONFLICT (id) DO UPDATE SET
    logo_url = EXCLUDED.logo_url,
    tagline = EXCLUDED.tagline;

-- Keep existing brands' logos pointing at bundled assets too
UPDATE brands SET logo_url = '/imges/honda_logo.png' WHERE id = 'honda';
UPDATE brands SET logo_url = '/imges/royal_enfield_logo.jpg' WHERE id = 'royal-enfield';
UPDATE brands SET logo_url = '/imges/tvs_logo.png' WHERE id = 'tvs';
UPDATE brands SET logo_url = '/imges/mahindra_logo.png' WHERE id = 'mahindra';

-- 2. Remove vehicles that are not referenced by any booking (fresh catalogs only)
DELETE FROM vehicle_colors WHERE vehicle_id IN (
    SELECT id FROM vehicles WHERE id NOT IN (SELECT DISTINCT vehicle_id FROM bookings WHERE vehicle_id IS NOT NULL)
);
DELETE FROM vehicles
WHERE id NOT IN (SELECT DISTINCT vehicle_id FROM bookings WHERE vehicle_id IS NOT NULL);

-- Give any booked legacy vehicle a working image so it never renders broken
UPDATE vehicles SET image_url = CASE brand_id
    WHEN 'honda' THEN '/imges/Activa_125.webp'
    WHEN 'royal-enfield' THEN '/imges/hunter_350.avif'
    WHEN 'tvs' THEN '/imges/TVS_Apache_RTR_160_4V__1_.jpg'
    WHEN 'mahindra' THEN '/imges/XUV_3XO.webp'
    WHEN 'hyundai' THEN '/imges/Baleno.avif'
    ELSE '/imges/hunter_350.avif' END
WHERE id IN (SELECT DISTINCT vehicle_id FROM bookings WHERE vehicle_id IS NOT NULL);

-- 3. The full portal fleet (ids are fixed so re-runs stay stable)
INSERT INTO vehicles (id, brand_id, model, type, category, engine_capacity, transmission, seats, price_per_day, price_per_hour, image_url, is_available, owner_email, stock_count, location) VALUES
-- Bikes
('b1000000-0000-0000-0000-000000000001', 'royal-enfield', 'Classic 350',        'BIKE', 'CRUISER',    '349 cc',   'Manual', 2, 1200.00, 130.00, '/imges/classic_350.avif',            true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000002', 'royal-enfield', 'Hunter 350',         'BIKE', 'ROADSTER',   '349 cc',   'Manual', 2, 1000.00, 130.00, '/imges/hunter_350.avif',             true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000003', 'royal-enfield', 'Meteor 350',         'BIKE', 'CRUISER',    '349 cc',   'Manual', 2, 1300.00, 130.00, '/imges/Meteor_350.jpg',              true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000004', 'royal-enfield', 'Bullet 350',         'BIKE', 'CRUISER',    '349 cc',   'Manual', 2, 1100.00, 130.00, '/imges/bullet_standered_350.webp',   true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000005', 'royal-enfield', 'Himalayan',          'BIKE', 'ADVENTURE',  '411 cc',   'Manual', 2, 1500.00, 150.00, '/imges/Himalayan.avif',              true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000006', 'tvs',           'Apache RTR 160',     'BIKE', 'NAKED',      '159.7 cc', 'Manual', 2,  600.00, 100.00, '/imges/TVS_Apache_RTR_160_4V__1_.jpg', true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000007', 'jawa',          'Jawa 42',            'BIKE', 'CLASSIC',    '293 cc',   'Manual', 2, 1100.00, 130.00, '/imges/jawa_42_bomber.jpg',          true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000008', 'yezdi',         'Scrambler',          'BIKE', 'SCRAMBLER',  '334 cc',   'Manual', 2, 1300.00, 130.00, '/imges/Scrambler.avif',              true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000009', 'yezdi',         'Adventure',          'BIKE', 'ADVENTURE',  '334 cc',   'Manual', 2, 1500.00, 150.00, '/imges/Adventure.avif',              true, 'owner@renteridee.in', 1, 'LPU'),
('b1000000-0000-0000-0000-000000000010', 'honda',         'Activa 125 Premium', 'BIKE', 'SCOOTER',    '124 cc',   'Automatic (CVT)', 2, 650.00, 80.00, '/imges/Activa_125.webp', true, 'owner@renteridee.in', 1, 'LPU'),
-- Cars
('c1000000-0000-0000-0000-000000000001', 'mahindra',      'XUV700',             'CAR',  'SUV',        '2.0L Turbo',      'Automatic', 7, 3500.00, 380.00, '/imges/XUV_5XO.avif',  true, 'owner@renteridee.in', 1, 'LPU'),
('c1000000-0000-0000-0000-000000000002', 'mahindra',      'XUV 3XO',            'CAR',  'COMPACT_SUV','1.2L Turbo',      'Automatic', 5, 2000.00, 350.00, '/imges/XUV_3XO.webp',  true, 'owner@renteridee.in', 1, 'LPU'),
('c1000000-0000-0000-0000-000000000003', 'suzuki',        'Baleno',             'CAR',  'HATCHBACK',  '1.2L DualJet',    'Automatic', 5, 1500.00, 320.00, '/imges/Baleno.avif',   true, 'owner@renteridee.in', 1, 'LPU'),
('c1000000-0000-0000-0000-000000000004', 'kia',           'Seltos',             'CAR',  'SUV',        '1.5L CRDi',       'Automatic', 5, 2500.00, 380.00, '/imges/Seltos.avif',   true, 'owner@renteridee.in', 1, 'LPU'),
('c1000000-0000-0000-0000-000000000005', 'kia',           'Sonet',              'CAR',  'COMPACT_SUV','1.0L Turbo',      'Automatic', 5, 1800.00, 350.00, '/imges/Sonet.jpg',     true, 'owner@renteridee.in', 1, 'LPU'),
('c1000000-0000-0000-0000-000000000006', 'tata',          'Nexon',              'CAR',  'COMPACT_SUV','1.2L Revotron',   'Automatic', 5, 1900.00, 350.00, '/imges/Nexon.avif',    true, 'owner@renteridee.in', 1, 'LPU')
ON CONFLICT (id) DO UPDATE SET
    model = EXCLUDED.model,
    price_per_day = EXCLUDED.price_per_day,
    price_per_hour = EXCLUDED.price_per_hour,
    image_url = EXCLUDED.image_url,
    is_available = EXCLUDED.is_available,
    owner_email = EXCLUDED.owner_email,
    stock_count = EXCLUDED.stock_count,
    location = EXCLUDED.location;

-- 4. Color swatches per vehicle
INSERT INTO vehicle_colors (vehicle_id, color_name, hex_code)
SELECT v.id, c.color_name, c.hex_code
FROM vehicles v,
     (VALUES ('Halcyon Green', '#4C7A5C'), ('Stealth Black', '#1A1A1A'), ('Signal Red', '#C62828')) AS c(color_name, hex_code)
WHERE v.type = 'BIKE'
  AND NOT EXISTS (SELECT 1 FROM vehicle_colors vc WHERE vc.vehicle_id = v.id);

INSERT INTO vehicle_colors (vehicle_id, color_name, hex_code)
SELECT v.id, c.color_name, c.hex_code
FROM vehicles v,
     (VALUES ('Pearl White', '#F5F5F5'), ('Midnight Black', '#0A0A0A'), ('Deep Blue', '#1A3A6B')) AS c(color_name, hex_code)
WHERE v.type = 'CAR'
  AND NOT EXISTS (SELECT 1 FROM vehicle_colors vc WHERE vc.vehicle_id = v.id);
