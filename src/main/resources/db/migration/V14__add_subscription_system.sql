-- V14: Subscription system
--
-- Adds subscription tier / status tracking to the existing tenant table,
-- and creates a new platform-level table for bKash payment verification requests.
--
-- Tier:   BASIC (free, default) | PROFESSIONAL (paid, ৳299/month)
-- Status: NONE | PENDING | ACTIVE | EXPIRED | REJECTED

-- ── 1. New columns on tenant ──────────────────────────────────────────────────

ALTER TABLE tenant
    ADD COLUMN subscription_tier        VARCHAR(20)  NOT NULL DEFAULT 'BASIC',
    ADD COLUMN subscription_status      VARCHAR(20)  NOT NULL DEFAULT 'NONE',
    ADD COLUMN subscription_expires_at  TIMESTAMP(6)         NULL,
    ADD COLUMN subscription_reviewed_at TIMESTAMP(6)         NULL,
    ADD COLUMN subscription_cooldown_until TIMESTAMP(6)      NULL;

-- ── 2. Platform-level subscription_request table ──────────────────────────────

CREATE TABLE subscription_request (
    request_id              VARCHAR(36)    NOT NULL,
    tenant_id               VARCHAR(36)    NOT NULL,
    bkash_sender_number     VARCHAR(20)    NOT NULL,
    bkash_transaction_ref   VARCHAR(100)           ,
    amount                  DECIMAL(10, 2)         ,
    months                  INT            NOT NULL DEFAULT 1,
    status                  VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    admin_note              VARCHAR(500)           ,
    requested_at            TIMESTAMP(6)   NOT NULL,
    reviewed_at             TIMESTAMP(6)           ,

    PRIMARY KEY (request_id)
);

CREATE INDEX idx_subscription_request_tenant
    ON subscription_request (tenant_id);

CREATE INDEX idx_subscription_request_status
    ON subscription_request (status);
