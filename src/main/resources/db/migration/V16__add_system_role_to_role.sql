-- V16: Add system_role column to role table
--
-- Marks system roles (Owner, Customer, Supplier) that cannot be deleted or renamed.

ALTER TABLE role
    ADD COLUMN system_role BOOLEAN NOT NULL DEFAULT FALSE;

-- Mark existing Owner roles as system roles
UPDATE role
SET system_role = TRUE
WHERE name IN ('Owner', 'Customer', 'Supplier');
