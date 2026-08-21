-- Add status column to coupon table
ALTER TABLE coupon ADD COLUMN status VARCHAR(255) DEFAULT 'ACTIVE';
