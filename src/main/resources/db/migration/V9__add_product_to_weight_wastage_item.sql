-- V9: Add product_id and update purchase_item_id in weight_wastage_item table
ALTER TABLE weight_wastage_item ADD COLUMN product_id BIGINT NULL;
ALTER TABLE weight_wastage_item MODIFY COLUMN purchase_item_id BIGINT NULL;
ALTER TABLE weight_wastage_item ADD CONSTRAINT fk_weight_wastage_item_product FOREIGN KEY (product_id) REFERENCES product (id);
