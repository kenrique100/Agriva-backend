CREATE TABLE IF NOT EXISTS species_requirement_profile (
                                                           id                   UUID PRIMARY KEY,
                                                           consumer_type        VARCHAR(20) NOT NULL,
    species_code         VARCHAR(50) NOT NULL,
    production_type      VARCHAR(30),
    growth_stage         VARCHAR(30),
    nutrient_code        VARCHAR(40) NOT NULL,
    minimum_value        NUMERIC(12,4),
    target_value         NUMERIC(12,4),
    maximum_value        NUMERIC(12,4),
    unit                 VARCHAR(20) NOT NULL,
    effective_from       DATE,
    effective_to         DATE,
    source_reference     VARCHAR(255),
    verification_status  VARCHAR(20) NOT NULL DEFAULT 'ESTIMATED',
    CONSTRAINT chk_srp_consumer CHECK (consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER')),
    CONSTRAINT chk_srp_status CHECK (verification_status IN ('VERIFIED','ESTIMATED','MISSING')),
    CONSTRAINT chk_srp_bounds CHECK (
(minimum_value IS NULL OR minimum_value >= 0) AND
(maximum_value IS NULL OR maximum_value <= 100) AND
(minimum_value IS NULL OR target_value IS NULL OR minimum_value <= target_value) AND
(target_value IS NULL OR maximum_value IS NULL OR target_value <= maximum_value))
    );

CREATE INDEX IF NOT EXISTS ix_srp_lookup
    ON species_requirement_profile (consumer_type, LOWER(species_code), production_type, growth_stage);
CREATE UNIQUE INDEX IF NOT EXISTS ux_srp_key
    ON species_requirement_profile (
    consumer_type, LOWER(species_code),
    COALESCE(production_type, ''),
    COALESCE(growth_stage, ''),
    nutrient_code,
    COALESCE(effective_from, DATE '1900-01-01'));

-- ---- Default POULTRY starter profile (crude protein 22%) ----
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'POULTRY', 'CHICKEN', 'MEAT', 'STARTER',
     'CRUDE_PROTEIN', 20, 22, 24, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- ---- Default POULTRY grower profile (crude protein 19%) ----
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'POULTRY', 'CHICKEN', 'MEAT', 'GROWER',
     'CRUDE_PROTEIN', 17, 19, 21, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- ---- Default POULTRY layer profile (crude protein 16%) ----
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'POULTRY', 'CHICKEN', 'EGG', 'LAYER',
     'CRUDE_PROTEIN', 15, 16, 18, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- ---- Default FISHERY tilapia grower profile (crude protein 28%) ----
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'FISHERY', 'TILAPIA', NULL, 'GROWER',
     'CRUDE_PROTEIN', 26, 28, 32, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');

-- ---- Default FISHERY catfish grower profile (crude protein 32%) ----
INSERT INTO species_requirement_profile
(id, consumer_type, species_code, production_type, growth_stage,
 nutrient_code, minimum_value, target_value, maximum_value, unit,
 effective_from, source_reference, verification_status)
VALUES
    (gen_random_uuid(), 'FISHERY', 'CATFISH', NULL, 'GROWER',
     'CRUDE_PROTEIN', 28, 32, 36, '%', DATE '2025-01-01', 'Agriva default', 'ESTIMATED');