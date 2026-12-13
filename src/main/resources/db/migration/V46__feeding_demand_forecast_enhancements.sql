ALTER TABLE demand_forecast
    ADD COLUMN IF NOT EXISTS consumer_type           VARCHAR(20),
    ADD COLUMN IF NOT EXISTS production_type         VARCHAR(30),
    ADD COLUMN IF NOT EXISTS growth_stage            VARCHAR(30),
    ADD COLUMN IF NOT EXISTS forecast_period_days    INT,
    ADD COLUMN IF NOT EXISTS assumptions_json        TEXT,
    ADD COLUMN IF NOT EXISTS weekly_breakdown_json   TEXT,
    ADD COLUMN IF NOT EXISTS monthly_breakdown_json  TEXT,
    ADD COLUMN IF NOT EXISTS feed_shortage_flag      BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS estimated_available_kg  NUMERIC(19,4);

ALTER TABLE demand_forecast
    ADD CONSTRAINT chk_df_consumer_type
        CHECK (consumer_type IS NULL
            OR consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER'));

-- Backfill consumer_type for existing rows
UPDATE demand_forecast
SET consumer_type = CASE
                        WHEN pond_id IS NOT NULL THEN 'FISHERY'
                        WHEN UPPER(species) IN ('TILAPIA','CATFISH','CARP','TROUT') THEN 'FISHERY'
                        ELSE 'POULTRY'
    END
WHERE consumer_type IS NULL;

CREATE INDEX IF NOT EXISTS ix_df_consumer_species
    ON demand_forecast (farm_id, consumer_type, LOWER(species))
    WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS ix_df_shortage
    ON demand_forecast (farm_id, feed_shortage_flag)
    WHERE deleted_at IS NULL AND feed_shortage_flag = TRUE;