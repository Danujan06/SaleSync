ALTER TABLE product_stock
    ADD CONSTRAINT chk_product_stock_quantity_non_negative CHECK (quantity >= 0),
    ADD CONSTRAINT chk_product_stock_reorder_non_negative CHECK (reorder_level >= 0);

ALTER TABLE transaction_items
    ADD COLUMN returned_quantity INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_transaction_items_returned_quantity CHECK (returned_quantity >= 0 AND returned_quantity <= quantity);

ALTER TABLE stock_movements
    ADD COLUMN reference_type VARCHAR(32) NULL AFTER reference_id,
    ADD COLUMN quantity_before INT NOT NULL DEFAULT 0 AFTER reason,
    ADD COLUMN quantity_after INT NOT NULL DEFAULT 0 AFTER quantity_before;

UPDATE stock_movements
SET reference_type = 'MANUAL_ADJUSTMENT'
WHERE reference_type IS NULL;
