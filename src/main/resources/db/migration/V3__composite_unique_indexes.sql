-- V3: Replace single-column unique indexes with composite (tenant_id, column) ones.
--
-- ddl-auto=update never drops an existing index, so these old constraints survive
-- even after the @Column(unique=true) annotations are removed. Without this
-- migration the second tenant to create a product coded "P001" gets a 500.

DROP PROCEDURE IF EXISTS drop_unique_index_by_column;
DROP PROCEDURE IF EXISTS drop_index_by_name;

DELIMITER //
CREATE PROCEDURE drop_unique_index_by_column(IN tbl_name VARCHAR(64), IN col_name VARCHAR(64))
BEGIN
    DECLARE idx_name VARCHAR(64);
    DECLARE done INT DEFAULT FALSE;
    DECLARE cur CURSOR FOR 
        SELECT INDEX_NAME 
        FROM information_schema.STATISTICS 
        WHERE TABLE_SCHEMA = DATABASE() 
          AND TABLE_NAME = tbl_name 
          AND COLUMN_NAME = col_name 
          AND INDEX_NAME != 'PRIMARY'
          AND INDEX_NAME NOT LIKE 'uk_%';
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = TRUE;

    OPEN cur;
    read_loop: LOOP
        FETCH cur INTO idx_name;
        IF done THEN
            LEAVE read_loop;
        END IF;
        
        SET @sql = CONCAT('ALTER TABLE `', tbl_name, '` DROP INDEX `', idx_name, '`');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END LOOP;
    CLOSE cur;
END //

CREATE PROCEDURE drop_index_by_name(IN tbl_name VARCHAR(64), IN idx_name VARCHAR(64))
BEGIN
    DECLARE idx_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO idx_exists 
    FROM information_schema.STATISTICS 
    WHERE TABLE_SCHEMA = DATABASE() 
      AND TABLE_NAME = tbl_name 
      AND INDEX_NAME = idx_name;
      
    IF idx_exists > 0 THEN
        SET @sql = CONCAT('ALTER TABLE `', tbl_name, '` DROP INDEX `', idx_name, '`');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- ── brand ─────────────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('brand', 'code');
CALL drop_index_by_name('brand', 'uk_brand_tenant_code');
ALTER TABLE brand ADD UNIQUE INDEX uk_brand_tenant_code (tenant_id, code);

-- ── category ──────────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('category', 'code');
CALL drop_index_by_name('category', 'uk_category_tenant_code');
ALTER TABLE category ADD UNIQUE INDEX uk_category_tenant_code (tenant_id, code);

-- ── deposit_category ──────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('deposit_category', 'name');
CALL drop_index_by_name('deposit_category', 'uk_deposit_category_tenant_name');
ALTER TABLE deposit_category ADD UNIQUE INDEX uk_deposit_category_tenant_name (tenant_id, name);

-- ── expense_category ──────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('expense_category', 'name');
CALL drop_index_by_name('expense_category', 'uk_expense_category_tenant_name');
ALTER TABLE expense_category ADD UNIQUE INDEX uk_expense_category_tenant_name (tenant_id, name);

-- ── payment_type ──────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('payment_type', 'name');
CALL drop_index_by_name('payment_type', 'uk_payment_type_tenant_name');
ALTER TABLE payment_type ADD UNIQUE INDEX uk_payment_type_tenant_name (tenant_id, name);

-- ── role ──────────────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('role', 'name');
CALL drop_index_by_name('role', 'uk_role_tenant_name');
ALTER TABLE role ADD UNIQUE INDEX uk_role_tenant_name (tenant_id, name);

-- ── product ───────────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('product', 'code');
CALL drop_index_by_name('product', 'uk_product_tenant_code');
ALTER TABLE product ADD UNIQUE INDEX uk_product_tenant_code (tenant_id, code);

CALL drop_unique_index_by_column('product', 'barcode');
CALL drop_index_by_name('product', 'uk_product_tenant_barcode');
ALTER TABLE product ADD UNIQUE INDEX uk_product_tenant_barcode (tenant_id, barcode);

-- ── purchase ──────────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('purchase', 'reference');
UPDATE purchase p1 JOIN purchase p2 ON p1.tenant_id = p2.tenant_id AND p1.reference = p2.reference AND p1.id > p2.id SET p1.reference = CONCAT(p1.reference, '-DUP-', p1.id);
CALL drop_index_by_name('purchase', 'uk_purchase_tenant_reference');
ALTER TABLE purchase ADD UNIQUE INDEX uk_purchase_tenant_reference (tenant_id, reference);

-- ── purchase_return ───────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('purchase_return', 'reference');
UPDATE purchase_return p1 JOIN purchase_return p2 ON p1.tenant_id = p2.tenant_id AND p1.reference = p2.reference AND p1.id > p2.id SET p1.reference = CONCAT(p1.reference, '-DUP-', p1.id);
CALL drop_index_by_name('purchase_return', 'uk_purchase_return_tenant_reference');
ALTER TABLE purchase_return ADD UNIQUE INDEX uk_purchase_return_tenant_reference (tenant_id, reference);

-- ── sale ──────────────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('sale', 'reference');
UPDATE sale s1 JOIN sale s2 ON s1.tenant_id = s2.tenant_id AND s1.reference = s2.reference AND s1.id > s2.id SET s1.reference = CONCAT(s1.reference, '-DUP-', s1.id);
CALL drop_index_by_name('sale', 'uk_sale_tenant_reference');
ALTER TABLE sale ADD UNIQUE INDEX uk_sale_tenant_reference (tenant_id, reference);

-- ── sale_return ───────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('sale_return', 'reference');
UPDATE sale_return s1 JOIN sale_return s2 ON s1.tenant_id = s2.tenant_id AND s1.reference = s2.reference AND s1.id > s2.id SET s1.reference = CONCAT(s1.reference, '-DUP-', s1.id);
CALL drop_index_by_name('sale_return', 'uk_sale_return_tenant_reference');
ALTER TABLE sale_return ADD UNIQUE INDEX uk_sale_return_tenant_reference (tenant_id, reference);

-- ── stock_adjustment ──────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('stock_adjustment', 'reference');
UPDATE stock_adjustment s1 JOIN stock_adjustment s2 ON s1.tenant_id = s2.tenant_id AND s1.reference = s2.reference AND s1.id > s2.id SET s1.reference = CONCAT(s1.reference, '-DUP-', s1.id);
CALL drop_index_by_name('stock_adjustment', 'uk_stock_adj_tenant_reference');
ALTER TABLE stock_adjustment ADD UNIQUE INDEX uk_stock_adj_tenant_reference (tenant_id, reference);

-- ── stock_transfer ────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('stock_transfer', 'reference');
UPDATE stock_transfer s1 JOIN stock_transfer s2 ON s1.tenant_id = s2.tenant_id AND s1.reference = s2.reference AND s1.id > s2.id SET s1.reference = CONCAT(s1.reference, '-DUP-', s1.id);
CALL drop_index_by_name('stock_transfer', 'uk_stock_transfer_tenant_reference');
ALTER TABLE stock_transfer ADD UNIQUE INDEX uk_stock_transfer_tenant_reference (tenant_id, reference);

-- ── stock_ledger ──────────────────────────────────────────────────────────────
CALL drop_unique_index_by_column('stock_ledger', 'reference');
UPDATE stock_ledger s1 JOIN stock_ledger s2 ON s1.tenant_id = s2.tenant_id AND s1.reference = s2.reference AND s1.id > s2.id SET s1.reference = CONCAT(s1.reference, '-DUP-', s1.id);
CALL drop_index_by_name('stock_ledger', 'uk_stock_ledger_tenant_reference');
ALTER TABLE stock_ledger ADD UNIQUE INDEX uk_stock_ledger_tenant_reference (tenant_id, reference);

-- ── user (email + mobile) ─────────────────────────────────────────────────────
CALL drop_unique_index_by_column('user', 'email');
CALL drop_index_by_name('user', 'uk_user_tenant_email');
ALTER TABLE `user` ADD UNIQUE INDEX uk_user_tenant_email (tenant_id, email);

CALL drop_unique_index_by_column('user', 'mobile');
CALL drop_index_by_name('user', 'uk_user_tenant_mobile');
ALTER TABLE `user` ADD UNIQUE INDEX uk_user_tenant_mobile (tenant_id, mobile);

-- ── product_stock ─────────────────────────────────────────────────────────────
CALL drop_index_by_name('product_stock', 'uk_product_stock_tenant');
ALTER TABLE product_stock ADD UNIQUE INDEX uk_product_stock_tenant (tenant_id, product_id, warehouse_id, outlet_id);
CALL drop_unique_index_by_column('product_stock', 'product_id');

-- Clean up helper procedures
DROP PROCEDURE IF EXISTS drop_unique_index_by_column;
DROP PROCEDURE IF EXISTS drop_index_by_name;
