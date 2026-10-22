-- V15: Add setup column to tenant table
--
-- Tracks whether the tenant has completed the 5-step onboarding setup:
-- 0 = setup in progress (or not yet completed)
-- 1 = setup completed

ALTER TABLE tenant
    ADD COLUMN setup INT NULL DEFAULT 0;
