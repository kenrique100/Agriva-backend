-- 1. Add new columns to Expense
ALTER TABLE expense
    ADD COLUMN source_type VARCHAR(40),
    ADD COLUMN source_id UUID,
    ADD COLUMN supplier VARCHAR(120);

-- 2. Add new columns to Income
ALTER TABLE income
    ADD COLUMN source_type VARCHAR(40),
    ADD COLUMN source_id UUID,
    ADD COLUMN customer_name VARCHAR(120),
    ADD COLUMN unit_price NUMERIC(19,4),
    ADD COLUMN quantity_unit VARCHAR(30),
    ADD COLUMN quantity_weight_kg NUMERIC(19,4);

-- 3. Partial Unique Indexes for Idempotency
CREATE UNIQUE INDEX idx_expense_source
    ON expense(farm_id, source_type, source_id)
    WHERE deleted_at IS NULL AND source_type IS NOT NULL AND source_id IS NOT NULL;

CREATE UNIQUE INDEX idx_income_source
    ON income(farm_id, source_type, source_id)
    WHERE deleted_at IS NULL AND source_type IS NOT NULL AND source_id IS NOT NULL;