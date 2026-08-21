-- Add status column to tax_rate table
ALTER TABLE tax_rate ADD COLUMN status VARCHAR(255) DEFAULT 'ACTIVE';
