-- Migration V10: Add optional to_warehouse_id to stock_transfer table for Warehouse-to-Warehouse transfers
ALTER TABLE stock_transfer
    ADD COLUMN to_warehouse_id BIGINT NULL AFTER to_outlet_id,
    ADD CONSTRAINT fk_stock_transfer_to_warehouse FOREIGN KEY (to_warehouse_id) REFERENCES warehouse(id);
