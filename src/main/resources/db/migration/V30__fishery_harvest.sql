CREATE TABLE harvest (
                         id                  UUID PRIMARY KEY,
                         farm_id             UUID NOT NULL,
                         pond_id             UUID NOT NULL,
                         species             VARCHAR(50) NOT NULL,
                         quantity            BIGINT NOT NULL,
                         total_weight_kg     NUMERIC(14,3),
                         harvested_at        DATE NOT NULL,
                         buyer               VARCHAR(100),
                         notes               VARCHAR(500),
                         linked_income_id    UUID,
                         override_withdrawal BOOLEAN NOT NULL DEFAULT FALSE,
                         override_reason     VARCHAR(500),
                         created_by_user_id  UUID,
                         created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                         CONSTRAINT fk_harvest_farm    FOREIGN KEY (farm_id)            REFERENCES farms (id) ON DELETE CASCADE,
                         CONSTRAINT fk_harvest_pond    FOREIGN KEY (pond_id)            REFERENCES ponds (id) ON DELETE CASCADE,
                         CONSTRAINT fk_harvest_income  FOREIGN KEY (linked_income_id)   REFERENCES income (id) ON DELETE SET NULL,
                         CONSTRAINT fk_harvest_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                         CONSTRAINT chk_harvest_quantity_positive CHECK (quantity > 0),
                         CONSTRAINT chk_harvest_weight_positive   CHECK (total_weight_kg IS NULL OR total_weight_kg > 0)
);

CREATE INDEX idx_harvest_farm_date ON harvest (farm_id, harvested_at DESC);
CREATE INDEX idx_harvest_pond_date ON harvest (pond_id, harvested_at DESC);
CREATE INDEX idx_harvest_income    ON harvest (linked_income_id) WHERE linked_income_id IS NOT NULL;

-- Treatment void columns (Stage C uses them; adding here so the schema is
-- complete before Stage C flips the behavior on).
ALTER TABLE treatment
    ADD COLUMN voided_at          TIMESTAMP,
    ADD COLUMN void_reason        VARCHAR(500),
    ADD COLUMN voided_by_user_id  UUID;

ALTER TABLE treatment
    ADD CONSTRAINT fk_treatment_voider
        FOREIGN KEY (voided_by_user_id) REFERENCES users (id) ON DELETE SET NULL;

-- Composite index that Stage C's withdrawal query needs.
CREATE INDEX idx_treatment_pond_species_live
    ON treatment (pond_id, LOWER(species))
    WHERE voided_at IS NULL;