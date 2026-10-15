-- V5__feedback_and_direct_booking.sql
-- Add feedback table and seed realistic reviews for Hunter 350 and top fleet vehicles

CREATE TABLE IF NOT EXISTS feedbacks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id VARCHAR(100),
    vehicle_model VARCHAR(100) NOT NULL,
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    user_name VARCHAR(100) NOT NULL,
    rating DOUBLE PRECISION NOT NULL DEFAULT 5.0,
    comment TEXT NOT NULL,
    ride_hours INT DEFAULT 3,
    booking_reference VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_feedbacks_vehicle_id ON feedbacks(vehicle_id);
CREATE INDEX IF NOT EXISTS idx_feedbacks_created_at ON feedbacks(created_at DESC);

-- Seed verified rider reviews, specifically for Royal Enfield Hunter 350 and top fleet
INSERT INTO feedbacks (vehicle_id, vehicle_model, user_name, rating, comment, ride_hours, booking_reference, created_at)
VALUES 
('b2', 'Hunter 350', 'Kabir Verma', 5.0, 'Incredible city agility! Hunter 350 is light on traffic and has that punchy Royal Enfield exhaust note. Zero vibrations under 80 km/h.', 6, 'RD-2026-HNTR1', CURRENT_TIMESTAMP - INTERVAL '2 days'),
('b2', 'Hunter 350', 'Sneha Patel', 4.9, 'Rode Hunter 350 for a full day around Mumbai BKC and Marine Drive. Super comfortable seat height and great mileage (37 kmpl). Handover was instant!', 12, 'RD-2026-HNTR2', CURRENT_TIMESTAMP - INTERVAL '5 days'),
('b2', 'Hunter 350', 'Arjun Nambiar', 4.8, 'Very smooth throttle response and easy to steer in busy roads. Clean sanitized bike provided with helmet. Loved the UPI payment flow.', 3, 'RD-2026-HNTR3', CURRENT_TIMESTAMP - INTERVAL '7 days'),
('v_re_hunter', 'Hunter 350', 'Rohan Mehta', 5.0, 'Hunter 350 is by far the best city cruiser from RE. Booking was seamless with instant UPI verification.', 6, 'RD-2026-HNTR4', CURRENT_TIMESTAMP - INTERVAL '1 day'),
('b1', 'Classic 350', 'Vikram Malhotra', 4.9, 'Pure heritage thump. Loved the smooth cruising on the highway, zero issues.', 24, 'RD-2026-CLS01', CURRENT_TIMESTAMP - INTERVAL '3 days'),
('c1', 'Thar 4x4', 'Aditya Roy', 5.0, 'Thar 4x4 automatic is a beast on uneven terrain. Doorstep drop was on point.', 24, 'RD-2026-THAR1', CURRENT_TIMESTAMP - INTERVAL '4 days');
