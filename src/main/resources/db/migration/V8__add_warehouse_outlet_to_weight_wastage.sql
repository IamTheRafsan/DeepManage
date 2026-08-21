-- V8: Add warehouse_id and outlet_id columns to weight_wastage table
ALTER TABLE weight_wastage ADD COLUMN warehouse_id BIGINT NULL;
ALTER TABLE weight_wastage ADD COLUMN outlet_id BIGINT NULL;

ALTER TABLE weight_wastage ADD CONSTRAINT fk_weight_wastage_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouse (id);
ALTER TABLE weight_wastage ADD CONSTRAINT fk_weight_wastage_outlet FOREIGN KEY (outlet_id) REFERENCES outlet (id);


