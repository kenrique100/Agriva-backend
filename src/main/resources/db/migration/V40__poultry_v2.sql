-- 1. New columns on poultry_batch
ALTER TABLE poultry_batch
    ADD COLUMN IF NOT EXISTS custom_species_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS production_type     VARCHAR(20),
    ADD COLUMN IF NOT EXISTS sex                 VARCHAR(20),
    ADD COLUMN IF NOT EXISTS growth_stage        VARCHAR(20);

-- 2. Backfill species + production_type from the old names
UPDATE poultry_batch SET species = 'CHICKEN', production_type = 'MEAT'     WHERE species = 'BROILER';
UPDATE poultry_batch SET species = 'CHICKEN', production_type = 'EGG'      WHERE species = 'LAYER';
UPDATE poultry_batch SET species = 'CHICKEN', production_type = 'BREEDER'  WHERE species = 'COCKEREL';
UPDATE poultry_batch SET production_type = 'UNSPECIFIED' WHERE production_type IS NULL;
UPDATE poultry_batch SET sex             = 'UNKNOWN'      WHERE sex IS NULL;

-- 3. Normalize stage string to the new enum names
UPDATE poultry_batch SET stage = UPPER(stage) WHERE stage IS NOT NULL;
UPDATE poultry_batch
SET stage = 'UNSPECIFIED'
WHERE stage IS NULL
   OR stage NOT IN ('STARTER','GROWER','FINISHER','LAYER','BREEDER','ADULT','UNSPECIFIED');
UPDATE poultry_batch SET growth_stage = stage WHERE growth_stage IS NULL;

-- 4. Replace the species CHECK constraint with the new biological set
ALTER TABLE poultry_batch DROP CONSTRAINT IF EXISTS chk_pbatch_species;
ALTER TABLE poultry_batch
    ADD CONSTRAINT chk_pbatch_species
        CHECK (species IN ('CHICKEN','TURKEY','DUCK','GOOSE','GUINEA_FOWL','QUAIL','PIGEON','OSTRICH','OTHER'));

ALTER TABLE poultry_batch
    ADD CONSTRAINT chk_pbatch_production_type
        CHECK (production_type IS NULL OR production_type IN
                                          ('MEAT','EGG','BREEDER','DUAL_PURPOSE','GROWER','UNSPECIFIED'));

ALTER TABLE poultry_batch
    ADD CONSTRAINT chk_pbatch_sex
        CHECK (sex IS NULL OR sex IN ('MALE','FEMALE','MIXED','UNKNOWN'));

ALTER TABLE poultry_batch
    ADD CONSTRAINT chk_pbatch_growth_stage
        CHECK (growth_stage IS NULL OR growth_stage IN
                                       ('STARTER','GROWER','FINISHER','LAYER','BREEDER','ADULT','UNSPECIFIED'));

-- 5. Population movement ledger
CREATE TABLE IF NOT EXISTS poultry_population_movement (
                                                           id                  UUID PRIMARY KEY,
                                                           farm_id             UUID NOT NULL,
                                                           house_id            UUID NOT NULL,
                                                           batch_id            UUID NOT NULL,
                                                           movement_type       VARCHAR(30) NOT NULL,
    quantity_delta      BIGINT NOT NULL,
    occurred_on         DATE NOT NULL,
    reason              VARCHAR(500),
    related_record_id   UUID,
    reversal_of         UUID,
    created_by_user_id  UUID,
    created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_ppm_farm    FOREIGN KEY (farm_id)            REFERENCES farms (id)         ON DELETE CASCADE,
    CONSTRAINT fk_ppm_house   FOREIGN KEY (house_id)           REFERENCES poultry_house (id) ON DELETE CASCADE,
    CONSTRAINT fk_ppm_batch   FOREIGN KEY (batch_id)           REFERENCES poultry_batch (id) ON DELETE CASCADE,
    CONSTRAINT fk_ppm_user    FOREIGN KEY (created_by_user_id) REFERENCES users (id)         ON DELETE SET NULL,
    CONSTRAINT fk_ppm_reversal FOREIGN KEY (reversal_of)       REFERENCES poultry_population_movement (id) ON DELETE SET NULL,
    CONSTRAINT chk_ppm_type CHECK (movement_type IN
('INITIAL_STOCKING','MORTALITY','TRANSFER_IN','TRANSFER_OUT','ADJUSTMENT','CULLED','REVERSAL'))
    );

CREATE INDEX IF NOT EXISTS idx_ppm_batch_date ON poultry_population_movement (batch_id, occurred_on DESC);
CREATE INDEX IF NOT EXISTS idx_ppm_house_date ON poultry_population_movement (house_id, occurred_on DESC);

-- 6. Backfill the population ledger for existing batches
INSERT INTO poultry_population_movement (
    id, farm_id, house_id, batch_id, movement_type,
    quantity_delta, occurred_on, reason, created_at
)
SELECT
    gen_random_uuid(),
    b.farm_id,
    b.house_id,
    b.id,
    'INITIAL_STOCKING',
    b.initial_count,
    b.arrival_date,
    'Backfilled from poultry_batch',
    NOW()
FROM poultry_batch b
WHERE b.initial_count IS NOT NULL
  AND b.initial_count > 0
  AND NOT EXISTS (
    SELECT 1 FROM poultry_population_movement m
    WHERE m.batch_id = b.id AND m.movement_type = 'INITIAL_STOCKING'
);