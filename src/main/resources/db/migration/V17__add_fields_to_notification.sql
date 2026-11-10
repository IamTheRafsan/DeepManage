-- V17: Add image, target_audience and target_tenant_ids to notification
--
-- Enables broadcasting notifications to all businesses or targeting one or multiple specific businesses.
-- target_tenant_ids can hold a single tenant ID or comma-separated tenant IDs: 'tenant1,tenant2,tenant3'

ALTER TABLE notification
    ADD COLUMN image_url VARCHAR(500) NULL,
    ADD COLUMN target_audience VARCHAR(20) NOT NULL DEFAULT 'ALL',
    ADD COLUMN target_tenant_ids TEXT NULL;
