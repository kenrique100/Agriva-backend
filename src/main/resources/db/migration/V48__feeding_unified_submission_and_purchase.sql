--   ingredient_stock_lot.purchase_expense_id
--   ingredient_stock_lot.expense_booking_status
--   ix_isl_purchase_expense

-- Verify they exist; no-op if already there (idempotent for fresh DBs).
ALTER TABLE ingredient_stock_lot
    ADD COLUMN IF NOT EXISTS purchase_expense_id UUID,
    ADD COLUMN IF NOT EXISTS expense_booking_status VARCHAR(20);

CREATE INDEX IF NOT EXISTS ix_isl_purchase_expense
    ON ingredient_stock_lot (purchase_expense_id)
    WHERE purchase_expense_id IS NOT NULL;

-- No schema change needed for the unified Kafka pipeline:
-- the topic `agriva.feeding.submission.staging` is auto-created by
-- FeedSubmissionKafkaConfig. The legacy 4 topics remain alive for
-- in-flight messages and can be removed in a follow-up once drained.