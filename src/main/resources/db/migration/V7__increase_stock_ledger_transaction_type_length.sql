-- Migration V7: Increase column length of transaction_type in stock_ledger
ALTER TABLE stock_ledger MODIFY COLUMN transaction_type VARCHAR(50);
