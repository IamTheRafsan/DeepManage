-- V6: The unique indexes V3 missed.
--
-- V3 converted the 18 constraints that were declared `unique = true` on entity
-- fields. These three were not in that list but exist in the database anyway --
-- left behind by ddl-auto=update from an older version of the model, which
-- creates an index when a field becomes unique and never removes it when the
-- annotation goes away. Hibernate's validate does not inspect indexes, so the
-- application starts happily and then fails at INSERT time:
--
--   Duplicate entry 'Main Warehouse' for key 'warehouse.UKdbmkeyi4co3vmnwnjxoocd4nh'
--
-- which is the second business ever to register hitting the first one's data.
--
-- Each is replaced with the (tenant_id, ...) equivalent rather than simply
-- dropped, so uniqueness still holds within a business -- the same treatment V3
-- gave every other constraint. The de-duplication UPDATE before each one is
-- there because production may already hold rows that only became duplicates
-- once the constraint changed shape.
--
-- Indexes are matched by shape, not by name: Hibernate's generated UK<hash>
-- names are deterministic but a database that was ever repaired by hand may
-- carry different ones. Anything unique on the table that does not already lead
-- with tenant_id is what we mean.

DROP PROCEDURE IF EXISTS drop_unscoped_unique_indexes;

DELIMITER //
CREATE PROCEDURE drop_unscoped_unique_indexes(IN tbl_name VARCHAR(64))
BEGIN
    DECLARE idx_name VARCHAR(64);
    DECLARE done INT DEFAULT FALSE;
    DECLARE cur CURSOR FOR
        SELECT DISTINCT s.INDEX_NAME
        FROM information_schema.STATISTICS s
        WHERE s.TABLE_SCHEMA = DATABASE()
          AND s.TABLE_NAME = tbl_name
          AND s.NON_UNIQUE = 0
          AND s.INDEX_NAME <> 'PRIMARY'
          -- Leading column is not tenant_id, i.e. the index is not tenant-scoped.
          AND NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS t
                          WHERE t.TABLE_SCHEMA = s.TABLE_SCHEMA
                            AND t.TABLE_NAME = s.TABLE_NAME
                            AND t.INDEX_NAME = s.INDEX_NAME
                            AND t.SEQ_IN_INDEX = 1
                            AND t.COLUMN_NAME = 'tenant_id');
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = TRUE;

    OPEN cur;
    drop_loop: LOOP
        FETCH cur INTO idx_name;
        IF done THEN
            LEAVE drop_loop;
        END IF;
        SET @sql = CONCAT('ALTER TABLE `', tbl_name, '` DROP INDEX `', idx_name, '`');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END LOOP;
    CLOSE cur;
END //
DELIMITER ;

-- ── warehouse.name ────────────────────────────────────────────────────────────
-- Every business provisions a warehouse called "Main Warehouse" at signup, so a
-- global unique index on name lets exactly one business exist.
UPDATE warehouse w1 JOIN warehouse w2
    ON w1.tenant_id = w2.tenant_id AND w1.name = w2.name AND w1.id > w2.id
SET w1.name = CONCAT(w1.name, ' (', w1.id, ')');

CALL drop_unscoped_unique_indexes('warehouse');
ALTER TABLE warehouse ADD UNIQUE INDEX uk_warehouse_tenant_name (tenant_id, name);

-- ── idempotency_records.idempotency_key ───────────────────────────────────────
-- The key is supplied by the client. Scoped globally, one business's key can
-- collide with another's and reject a legitimate request -- and the lookup
-- (existsByIdempotencyKey) is already tenant-filtered by @TenantId, so the index
-- must be scoped the same way for the two to agree.
UPDATE idempotency_records i1 JOIN idempotency_records i2
    ON i1.tenant_id = i2.tenant_id AND i1.idempotency_key = i2.idempotency_key AND i1.id > i2.id
SET i1.idempotency_key = CONCAT(i1.idempotency_key, '-DUP-', i1.id);

CALL drop_unscoped_unique_indexes('idempotency_records');
ALTER TABLE idempotency_records ADD UNIQUE INDEX uk_idempotency_tenant_key (tenant_id, idempotency_key);

-- ── product_stock ─────────────────────────────────────────────────────────────
-- V3 added uk_product_stock_tenant but could not remove the old three-column
-- constraint: its DROP was filtered out by a NOT LIKE 'uk_%' guard that matches
-- Hibernate's generated UK<hash> names case-insensitively.
--
-- That old index is also the one backing the product_id foreign key, and InnoDB
-- refuses to drop the last index a constraint depends on (errno 1553). The new
-- unique index leads with tenant_id so it does not qualify. Hence an explicit
-- product_id index first, then the drop.
CREATE INDEX idx_product_stock_product ON product_stock (product_id);
CALL drop_unscoped_unique_indexes('product_stock');

DROP PROCEDURE IF EXISTS drop_unscoped_unique_indexes;
