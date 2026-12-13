ALTER TABLE ingredient_stock_lot
    ADD COLUMN IF NOT EXISTS purchase_expense_id UUID,
    ADD COLUMN IF NOT EXISTS expense_booking_status VARCHAR(20);

CREATE INDEX IF NOT EXISTS ix_isl_purchase_expense
    ON ingredient_stock_lot (purchase_expense_id)
    WHERE purchase_expense_id IS NOT NULL;