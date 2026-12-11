-- Water table foreign keys
ALTER TABLE water_reading
    ADD CONSTRAINT fk_water_reading_farm
        FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_water_reading_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE;

ALTER TABLE water_treatment
    ADD CONSTRAINT fk_water_treatment_farm
        FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_water_treatment_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE;

ALTER TABLE water_monitoring_plan
    ADD CONSTRAINT fk_water_plan_farm
        FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_water_plan_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE;

ALTER TABLE water_lab_analysis
    ADD CONSTRAINT fk_water_lab_farm
        FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_water_lab_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE;

-- Water threshold uniqueness: farm-specific row wins over NULL (global).
CREATE UNIQUE INDEX ux_water_threshold_farm_species_stage_param
    ON water_threshold (
                        COALESCE(farm_id, '00000000-0000-0000-0000-000000000000'::UUID),
                        species, stage, parameter);

-- Historical stock-balance query support
CREATE INDEX idx_psm_pond_species_date
    ON pond_stock_movement (pond_id, LOWER(species), occurred_on);

-- Batch head counts must be non-negative
ALTER TABLE fishery_batch
    ADD CONSTRAINT chk_fb_head_counts_non_negative
        CHECK (current_head_count >= 0 AND initial_head_count >= 0);

-- Cost booking retry metadata (for future scheduler)
ALTER TABLE cost_booking
    ADD COLUMN retry_count INT NOT NULL DEFAULT 0,
    ADD COLUMN next_retry_at TIMESTAMPTZ;

CREATE INDEX idx_cost_booking_retry
    ON cost_booking (status, next_retry_at)
    WHERE status = 'FAILED';