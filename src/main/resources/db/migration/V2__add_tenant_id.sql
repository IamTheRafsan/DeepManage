-- V2: Add tenant_id to every tenant-scoped table.
--
-- Strategy:
--   1. Create platform-level tenant management tables (tenant, account, membership, membership_role).
--   2. Insert a default Tenant row representing the existing single customer.
--   3. Backfill existing users into accounts, memberships, and membership roles.
--   4. Add tenant_id as nullable to every BaseEntity table.
--   5. Backfill every existing row to the default tenant.
--   6. Tighten to NOT NULL.
--
-- The default tenant id is a fixed UUID so later migrations and seed scripts
-- can reference it without a lookup.

-- ── 1. Create tenant & account management tables ──────────────────────────────
CREATE TABLE tenant (
    tenant_id VARCHAR(36) NOT NULL,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,
    plan VARCHAR(40) NULL,
    created_at DATETIME(6) NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (tenant_id),
    UNIQUE KEY uk_tenant_slug (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE account (
    account_id VARCHAR(36) NOT NULL,
    email VARCHAR(190) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(255) NULL,
    status VARCHAR(20) NOT NULL,
    email_verified BIT(1) NOT NULL,
    created_at DATETIME(6) NULL,
    updated_at DATETIME(6) NULL,
    last_login_at DATETIME(6) NULL,
    PRIMARY KEY (account_id),
    UNIQUE KEY uk_account_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE membership (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_id VARCHAR(36) NOT NULL,
    tenant_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(100) NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NULL,
    updated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_membership_account_tenant (account_id, tenant_id),
    CONSTRAINT fk_membership_account FOREIGN KEY (account_id) REFERENCES account (account_id) ON DELETE CASCADE,
    CONSTRAINT fk_membership_tenant FOREIGN KEY (tenant_id) REFERENCES tenant (tenant_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE membership_role (
    membership_id BIGINT NOT NULL,
    role_id VARCHAR(255) NOT NULL,
    PRIMARY KEY (membership_id, role_id),
    CONSTRAINT fk_mem_role_membership FOREIGN KEY (membership_id) REFERENCES membership (id) ON DELETE CASCADE,
    CONSTRAINT fk_mem_role_role FOREIGN KEY (role_id) REFERENCES role (role_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ── 2. Default tenant ────────────────────────────────────────────────────────
INSERT IGNORE INTO tenant (tenant_id, name, slug, status, plan, created_at, updated_at)
VALUES ('00000000-0000-0000-0000-000000000001',
        'Default',
        'default',
        'ACTIVE',
        'STANDARD',
        NOW(),
        NOW());

-- ── 3. Backfill existing users into accounts & memberships ───────────────────
INSERT INTO account (account_id, email, password_hash, display_name, status, email_verified, created_at, updated_at)
SELECT UUID(), email, password, COALESCE(first_name, email), 'ACTIVE', 1, NOW(), NOW()
FROM `user`
WHERE email IS NOT NULL AND password IS NOT NULL AND email != '' AND password != '';

INSERT INTO membership (account_id, tenant_id, user_id, status, created_at, updated_at)
SELECT a.account_id, '00000000-0000-0000-0000-000000000001', u.user_id, 'ACTIVE', NOW(), NOW()
FROM account a
JOIN `user` u ON a.email = u.email;

INSERT INTO membership_role (membership_id, role_id)
SELECT m.id, ur.role_id
FROM membership m
JOIN user_role ur ON m.user_id = ur.user_id;

-- ── 2. Add nullable tenant_id columns ────────────────────────────────────────
ALTER TABLE audit_log          ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE brand              ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE category           ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE coupon             ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE deposit            ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE deposit_category   ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE expense            ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE expense_category   ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE idempotency_records ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE notification       ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE outlet             ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE payment_collection ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE payment_type       ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE product            ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE product_stock      ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE purchase           ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE purchase_item      ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE purchase_return    ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE purchase_return_item ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE role               ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE sale               ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE sale_item          ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE sale_return        ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE sale_return_item   ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE shop_settings      ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE stock_adj_item     ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE stock_adjustment   ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE stock_ledger       ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE stock_transfer     ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE stock_transfer_item ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE tax_rate           ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE `user`             ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE warehouse          ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE weight_less        ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE weight_less_item   ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE weight_wastage     ADD COLUMN tenant_id VARCHAR(36) NULL;
ALTER TABLE weight_wastage_item ADD COLUMN tenant_id VARCHAR(36) NULL;

-- ── 3. Backfill ───────────────────────────────────────────────────────────────
UPDATE audit_log           SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE brand               SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE category            SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE coupon              SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE deposit             SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE deposit_category    SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE expense             SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE expense_category    SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE idempotency_records SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE notification        SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE outlet              SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE payment_collection  SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE payment_type        SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE product             SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE product_stock       SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE purchase            SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE purchase_item       SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE purchase_return     SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE purchase_return_item SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE role                SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE sale                SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE sale_item           SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE sale_return         SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE sale_return_item    SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE shop_settings       SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE stock_adj_item      SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE stock_adjustment    SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE stock_ledger        SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE stock_transfer      SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE stock_transfer_item SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE tax_rate            SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE `user`              SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE warehouse           SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE weight_less         SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE weight_less_item    SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE weight_wastage      SET tenant_id = '00000000-0000-0000-0000-000000000001';
UPDATE weight_wastage_item SET tenant_id = '00000000-0000-0000-0000-000000000001';

-- ── 4. Enforce NOT NULL ───────────────────────────────────────────────────────
ALTER TABLE audit_log           MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE brand               MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE category            MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE coupon              MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE deposit             MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE deposit_category    MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE expense             MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE expense_category    MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE idempotency_records MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE notification        MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE outlet              MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE payment_collection  MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE payment_type        MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE product             MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE product_stock       MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE purchase            MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE purchase_item       MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE purchase_return     MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE purchase_return_item MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE role                MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE sale                MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE sale_item           MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE sale_return         MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE sale_return_item    MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE shop_settings       MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE stock_adj_item      MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE stock_adjustment    MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE stock_ledger        MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE stock_transfer      MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE stock_transfer_item MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE tax_rate            MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE `user`              MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE warehouse           MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE weight_less         MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE weight_less_item    MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE weight_wastage      MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
ALTER TABLE weight_wastage_item MODIFY COLUMN tenant_id VARCHAR(36) NOT NULL;
