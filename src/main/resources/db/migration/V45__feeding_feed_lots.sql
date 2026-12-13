-- 1. Extend feed_batch with lot fields
ALTER TABLE feed_batch
    ADD COLUMN IF NOT EXISTS lot_code                VARCHAR(100),
    ADD COLUMN IF NOT EXISTS remaining_quantity_kg   NUMERIC(19,4),
    ADD COLUMN IF NOT EXISTS reserved_quantity_kg    NUMERIC(19,4) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS expiry_date             DATE,
    ADD COLUMN IF NOT EXISTS quality_status          VARCHAR(20) NOT NULL DEFAULT 'OK',
    ADD COLUMN IF NOT EXISTS storage_location        VARCHAR(120),
    ADD COLUMN IF NOT EXISTS production_status       VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    ADD COLUMN IF NOT EXISTS version                 BIGINT NOT NULL DEFAULT 0;

ALTER TABLE feed_batch
    ADD CONSTRAINT chk_feed_batch_quality CHECK (quality_status IN
                                                 ('OK','DAMAGED','QUARANTINED','EXPIRED')),
    ADD CONSTRAINT chk_feed_batch_production_status CHECK (production_status IN
        ('AVAILABLE','DEPLETED','EXPIRED','DISCARDED'));

-- Backfill lot_code for existing rows; leave remaining_quantity_kg NULL.
-- NULL remaining means "not tracked at lot level — use farm_feed_store aggregate".
UPDATE feed_batch
SET lot_code = 'OPENING-' || SUBSTRING(id::text, 1, 8)
WHERE lot_code IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS ux_feed_batch_farm_lot
    ON feed_batch (farm_id, lot_code)
    WHERE lot_code IS NOT NULL;

CREATE INDEX IF NOT EXISTS ix_feed_batch_fifo
    ON feed_batch (farm_id, expiry_date NULLS LAST, production_date ASC, created_at ASC)
    WHERE remaining_quantity_kg IS NOT NULL AND remaining_quantity_kg > 0;

CREATE INDEX IF NOT EXISTS ix_feed_batch_expired
    ON feed_batch (farm_id, expiry_date)
    WHERE expiry_date IS NOT NULL AND remaining_quantity_kg > 0;

-- 2. Movement ledger
CREATE TABLE IF NOT EXISTS feed_store_movement (
                                                   id                    UUID PRIMARY KEY,
                                                   farm_id               UUID NOT NULL,
                                                   feed_batch_id         UUID,
                                                   movement_type         VARCHAR(40) NOT NULL,
    quantity_kg           NUMERIC(19,4) NOT NULL,
    source_type           VARCHAR(40),
    source_id             UUID,
    performed_by_user_id  UUID,
    performed_at          TIMESTAMP NOT NULL DEFAULT NOW(),
    notes                 VARCHAR(500),
    CONSTRAINT fk_fsm_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
    CONSTRAINT fk_fsm_batch FOREIGN KEY (feed_batch_id) REFERENCES feed_batch (id) ON DELETE SET NULL,
    CONSTRAINT fk_fsm_user FOREIGN KEY (performed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_fsm_type CHECK (movement_type IN (
                                   'RECEIPT','CONSUMPTION',
                                   'ADJUSTMENT_IN','ADJUSTMENT_OUT',
                                   'WASTE','EXPIRED',
                                   'TRANSFER_IN','TRANSFER_OUT')),
    CONSTRAINT chk_fsm_qty_positive CHECK (quantity_kg > 0)
    );

CREATE INDEX IF NOT EXISTS ix_fsm_farm_date
    ON feed_store_movement (farm_id, performed_at DESC);
CREATE INDEX IF NOT EXISTS ix_fsm_batch
    ON feed_store_movement (feed_batch_id)
    WHERE feed_batch_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_fsm_source
    ON feed_store_movement (source_type, source_id)
    WHERE source_type IS NOT NULL;

-- 3. Backfill ledger with an initial RECEIPT per existing lot (transparency — no
--    state change; only makes the ledger non-empty for reconciliation).
INSERT INTO feed_store_movement (
    id, farm_id, feed_batch_id, movement_type, quantity_kg, source_type, source_id, notes
)
SELECT gen_random_uuid(),
       b.farm_id,
       b.id,
       'RECEIPT',
       b.produced_kg,
       'MIGRATION_BACKFILL',
       b.id,
       'Opening-balance receipt recorded by V53 for lot ' || COALESCE(b.lot_code, 'n/a')
FROM feed_batch b
WHERE NOT EXISTS (
    SELECT 1 FROM feed_store_movement m
    WHERE m.feed_batch_id = b.id AND m.movement_type = 'RECEIPT'
);