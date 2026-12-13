ALTER TABLE demand_forecast
    ADD COLUMN IF NOT EXISTS house_id UUID;

CREATE INDEX IF NOT EXISTS ix_df_house
    ON demand_forecast (farm_id, house_id)
    WHERE deleted_at IS NULL AND house_id IS NOT NULL;

ALTER TABLE feed_formulation_forecast
    ADD COLUMN IF NOT EXISTS reject_reason VARCHAR(500),
    ADD COLUMN IF NOT EXISTS retry_count   INTEGER NOT NULL DEFAULT 0;

ALTER TABLE feed_formulation_forecast
    ADD CONSTRAINT chk_fff_retry_count_non_negative
        CHECK (retry_count >= 0);

CREATE INDEX IF NOT EXISTS ix_fff_farm_retries
    ON feed_formulation_forecast (farm_id, retry_count)
    WHERE deleted_at IS NULL AND retry_count > 0;