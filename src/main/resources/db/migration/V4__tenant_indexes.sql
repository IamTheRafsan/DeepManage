-- V4: Add composite indexes leading with tenant_id on hot query paths.
--
-- Every query now carries tenant_id in its WHERE clause. The existing
-- single-column indexes on these tables become far less selective at thousands
-- of tenants — a full-table scan across all tenants to find one tenant's rows.
-- These indexes make the common read paths fast regardless of tenant count.

-- ── product ───────────────────────────────────────────────────────────────────
CREATE INDEX idx_product_tenant ON product (tenant_id);

-- ── sale + items ──────────────────────────────────────────────────────────────
CREATE INDEX idx_sale_tenant_date ON sale (tenant_id, sale_date);
CREATE INDEX idx_sale_item_tenant ON sale_item (tenant_id);

-- ── purchase + items ──────────────────────────────────────────────────────────
CREATE INDEX idx_purchase_tenant_date ON purchase (tenant_id, purchase_date);
CREATE INDEX idx_purchase_item_tenant ON purchase_item (tenant_id);

-- ── stock ─────────────────────────────────────────────────────────────────────
CREATE INDEX idx_stock_ledger_tenant ON stock_ledger (tenant_id);
CREATE INDEX idx_stock_adjustment_tenant ON stock_adjustment (tenant_id);
CREATE INDEX idx_stock_transfer_tenant ON stock_transfer (tenant_id);
CREATE INDEX idx_product_stock_tenant ON product_stock (tenant_id);

-- ── user (customer / supplier lookups) ───────────────────────────────────────
CREATE INDEX idx_user_tenant ON `user` (tenant_id);

-- ── expense / deposit ─────────────────────────────────────────────────────────
CREATE INDEX idx_expense_tenant ON expense (tenant_id);
CREATE INDEX idx_deposit_tenant ON deposit (tenant_id);

-- ── audit log ─────────────────────────────────────────────────────────────────
CREATE INDEX idx_audit_log_tenant ON audit_log (tenant_id);
