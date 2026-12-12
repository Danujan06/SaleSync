ALTER TABLE stock_movements
    ADD COLUMN transaction_id BIGINT NULL AFTER reference_type;

CREATE INDEX idx_stock_movements_transaction_id ON stock_movements (transaction_id);
