
-- 1. Ingredient catalogue additions
ALTER TABLE ingredient
    ADD COLUMN IF NOT EXISTS category    VARCHAR(30),
    ADD COLUMN IF NOT EXISTS active      BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS description VARCHAR(500);

ALTER TABLE ingredient
    ADD CONSTRAINT chk_ingredient_category
        CHECK (category IS NULL OR category IN
                                   ('ENERGY','PROTEIN','OILS_AND_FATS','MINERALS',
                                    'AMINO_ACIDS','VITAMINS_AND_ADDITIVES','OTHER'));

-- 2. Nutrient profiles
CREATE TABLE IF NOT EXISTS ingredient_nutrient_profile (
                                                           id                   UUID PRIMARY KEY,
                                                           ingredient_id        UUID NOT NULL,
                                                           nutrient_code        VARCHAR(40) NOT NULL,
    nutrient_value       NUMERIC(12,4) NOT NULL,
    unit                 VARCHAR(20) NOT NULL,
    verification_status  VARCHAR(20) NOT NULL DEFAULT 'ESTIMATED',
    source_reference     VARCHAR(255),
    effective_from       DATE,
    effective_to         DATE,
    CONSTRAINT fk_inp_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
    CONSTRAINT chk_inp_status CHECK (verification_status IN ('VERIFIED','ESTIMATED','MISSING')),
    CONSTRAINT chk_inp_value_non_negative CHECK (nutrient_value >= 0)
    );

CREATE UNIQUE INDEX IF NOT EXISTS ux_inp_ingredient_nutrient
    ON ingredient_nutrient_profile (ingredient_id, nutrient_code);
CREATE INDEX IF NOT EXISTS ix_inp_ingredient
    ON ingredient_nutrient_profile (ingredient_id);
CREATE INDEX IF NOT EXISTS ix_inp_code_verified
    ON ingredient_nutrient_profile (nutrient_code)
    WHERE verification_status = 'VERIFIED';

-- 3. Applicability
CREATE TABLE IF NOT EXISTS ingredient_applicability (
                                                        id                UUID PRIMARY KEY,
                                                        ingredient_id     UUID NOT NULL,
                                                        consumer_type     VARCHAR(20) NOT NULL,
    species_code      VARCHAR(50),
    production_type   VARCHAR(30),
    growth_stage      VARCHAR(30),
    min_inclusion_pct NUMERIC(7,4),
    max_inclusion_pct NUMERIC(7,4),
    CONSTRAINT fk_ia_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
    CONSTRAINT chk_ia_consumer_type CHECK (consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER')),
    CONSTRAINT chk_ia_pct_bounds CHECK (
(min_inclusion_pct IS NULL OR min_inclusion_pct >= 0) AND
(max_inclusion_pct IS NULL OR max_inclusion_pct <= 100) AND
(min_inclusion_pct IS NULL OR max_inclusion_pct IS NULL
 OR min_inclusion_pct <= max_inclusion_pct))
    );

CREATE INDEX IF NOT EXISTS ix_ia_ingredient ON ingredient_applicability (ingredient_id);
CREATE INDEX IF NOT EXISTS ix_ia_consumer_species
    ON ingredient_applicability (consumer_type, species_code);

-- 4. Stock lots
CREATE TABLE IF NOT EXISTS ingredient_stock_lot (
                                                    id                 UUID PRIMARY KEY,
                                                    farm_id            UUID NOT NULL,
                                                    ingredient_id      UUID NOT NULL,
                                                    lot_code           VARCHAR(100) NOT NULL,
    quantity_on_hand   NUMERIC(19,4) NOT NULL DEFAULT 0,
    quantity_reserved  NUMERIC(19,4) NOT NULL DEFAULT 0,
    unit               VARCHAR(10) NOT NULL,
    expiry_date        DATE,
    storage_location   VARCHAR(120),
    received_at        TIMESTAMP,
    supplier           VARCHAR(200),
    unit_cost          NUMERIC(19,4),
    version            BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_isl_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
    CONSTRAINT fk_isl_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
    CONSTRAINT chk_isl_unit CHECK (unit IN ('KG','L','EACH')),
    CONSTRAINT chk_isl_qty_non_negative CHECK (quantity_on_hand >= 0),
    CONSTRAINT chk_isl_reserved_non_negative CHECK (quantity_reserved >= 0)
    );

CREATE UNIQUE INDEX IF NOT EXISTS ux_isl_farm_lot_code
    ON ingredient_stock_lot (farm_id, lot_code);
CREATE INDEX IF NOT EXISTS ix_isl_farm_ingredient
    ON ingredient_stock_lot (farm_id, ingredient_id);
CREATE INDEX IF NOT EXISTS ix_isl_fifo
    ON ingredient_stock_lot (farm_id, ingredient_id, expiry_date NULLS LAST)
    WHERE quantity_on_hand > 0;

-- 5. Stock movements
CREATE TABLE IF NOT EXISTS ingredient_stock_movement (
                                                         id                   UUID PRIMARY KEY,
                                                         farm_id              UUID NOT NULL,
                                                         ingredient_id        UUID NOT NULL,
                                                         lot_id               UUID,
                                                         movement_type        VARCHAR(40) NOT NULL,
    quantity             NUMERIC(19,4) NOT NULL,
    unit                 VARCHAR(10) NOT NULL,
    source_type          VARCHAR(40),
    source_id            UUID,
    performed_by_user_id UUID,
    performed_at         TIMESTAMP NOT NULL DEFAULT NOW(),
    notes                VARCHAR(500),
    CONSTRAINT fk_ism_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
    CONSTRAINT fk_ism_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
    CONSTRAINT fk_ism_lot FOREIGN KEY (lot_id) REFERENCES ingredient_stock_lot (id) ON DELETE SET NULL,
    CONSTRAINT fk_ism_user FOREIGN KEY (performed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_ism_type CHECK (movement_type IN (
                                   'PURCHASE_RECEIPT','FARM_PRODUCE_RECEIPT','TRANSFER_IN','TRANSFER_OUT',
                                   'PRODUCTION_CONSUMPTION','ADJUSTMENT_IN','ADJUSTMENT_OUT',
                                   'WASTE','EXPIRED','RESERVATION','RESERVATION_RELEASE')),
    CONSTRAINT chk_ism_qty_positive CHECK (quantity > 0)
    );

CREATE INDEX IF NOT EXISTS ix_ism_farm_ingredient
    ON ingredient_stock_movement (farm_id, ingredient_id, performed_at DESC);
CREATE INDEX IF NOT EXISTS ix_ism_lot
    ON ingredient_stock_movement (lot_id) WHERE lot_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_ism_source
    ON ingredient_stock_movement (source_type, source_id)
    WHERE source_type IS NOT NULL;

-- 6. Backfill: opening-balance lot per ingredient that has stock on hand
INSERT INTO ingredient_stock_lot (
    id, farm_id, ingredient_id, lot_code,
    quantity_on_hand, unit, received_at, storage_location
)
SELECT
    gen_random_uuid(),
    s.farm_id,
    s.ingredient_id,
    'OPENING-' || TO_CHAR(NOW(), 'YYYYMMDD') || '-' || SUBSTRING(s.ingredient_id::text, 1, 8),
    s.quantity_on_hand,
    s.unit,
    NOW(),
    'OPENING BALANCE'
FROM ingredient_stock s
WHERE s.quantity_on_hand > 0
  AND NOT EXISTS (
    SELECT 1 FROM ingredient_stock_lot l
    WHERE l.farm_id = s.farm_id AND l.ingredient_id = s.ingredient_id
);