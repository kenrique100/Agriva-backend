CREATE TABLE pond_stock_movement (
                                     id                  UUID PRIMARY KEY,
                                     farm_id             UUID NOT NULL,
                                     pond_id             UUID NOT NULL,
                                     species             VARCHAR(50) NOT NULL,
                                     movement_type       VARCHAR(20) NOT NULL,
                                     quantity_delta      BIGINT NOT NULL,
                                     average_weight_g    NUMERIC(12,2),
                                     total_weight_kg     NUMERIC(14,3),
                                     occurred_on         DATE NOT NULL,
                                     batch_id            UUID,
                                     related_pond_id     UUID,
                                     related_record_id   UUID,
                                     reason              VARCHAR(500),
                                     created_by_user_id  UUID,
                                     created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                                     CONSTRAINT fk_psm_farm    FOREIGN KEY (farm_id)            REFERENCES farms (id) ON DELETE CASCADE,
                                     CONSTRAINT fk_psm_pond    FOREIGN KEY (pond_id)            REFERENCES ponds (id) ON DELETE CASCADE,
                                     CONSTRAINT fk_psm_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                     CONSTRAINT chk_psm_type   CHECK (movement_type IN ('STOCKING','MORTALITY','HARVEST','TRANSFER_IN','TRANSFER_OUT','ADJUSTMENT','VOID'))
);

CREATE INDEX idx_psm_pond_date       ON pond_stock_movement (pond_id, occurred_on DESC);
CREATE INDEX idx_psm_farm_type_date  ON pond_stock_movement (farm_id, movement_type, occurred_on DESC);
CREATE INDEX idx_psm_batch           ON pond_stock_movement (batch_id) WHERE batch_id IS NOT NULL;

INSERT INTO pond_stock_movement (
    id, farm_id, pond_id, species, movement_type,
    quantity_delta, average_weight_g, occurred_on,
    reason, created_at
)
SELECT
    gen_random_uuid(),
    p.farm_id,
    s.pond_id,
    TRIM(s.species),
    'STOCKING',
    s.quantity,
    s.average_weight_g,
    COALESCE(s.stocked_at, CURRENT_DATE),
    'Backfilled from pond_stock',
    NOW()
FROM pond_stock s
         JOIN ponds p ON p.id = s.pond_id;

INSERT INTO pond_stock_movement (
    id, farm_id, pond_id, species, movement_type,
    quantity_delta, occurred_on, related_record_id, reason, created_at
)
SELECT
    gen_random_uuid(),
    m.farm_id,
    m.pond_id,
    TRIM(m.species),
    'MORTALITY',
    -m.quantity,
    m.recorded_at,
    m.id,
    'Backfilled from mortality_record',
    NOW()
FROM mortality_record m;

WITH ranked AS (
    SELECT id, pond_id, species,
           LOWER(TRIM(species)) AS species_key,
           ROW_NUMBER() OVER (
               PARTITION BY pond_id, LOWER(TRIM(species))
               ORDER BY stocked_at ASC NULLS LAST, id ASC
           ) AS rn
    FROM pond_stock
),
     survivors AS (
         SELECT id, pond_id, species AS original_species, species_key
         FROM ranked
         WHERE rn = 1
     ),
     aggregated AS (
         SELECT
             pond_id,
             LOWER(TRIM(species)) AS species_key,
             SUM(quantity) AS total_qty,
             MIN(stocked_at) AS first_stocked,
             CASE WHEN SUM(CASE WHEN average_weight_g IS NOT NULL AND quantity > 0 THEN quantity ELSE 0 END) > 0
                      THEN SUM(CASE WHEN average_weight_g IS NOT NULL AND quantity > 0 THEN average_weight_g * quantity ELSE 0 END)
                     / SUM(CASE WHEN average_weight_g IS NOT NULL AND quantity > 0 THEN quantity ELSE 0 END)
                  ELSE NULL
                 END AS weighted_avg
         FROM pond_stock
         GROUP BY pond_id, LOWER(TRIM(species))
     )
UPDATE pond_stock ps
SET species          = TRIM(surv.original_species),
    quantity         = agg.total_qty,
    average_weight_g = COALESCE(agg.weighted_avg, ps.average_weight_g),
    stocked_at       = COALESCE(agg.first_stocked, ps.stocked_at)
    FROM survivors surv
JOIN aggregated agg ON agg.pond_id = surv.pond_id AND agg.species_key = surv.species_key
WHERE ps.id = surv.id;

DELETE FROM pond_stock
WHERE id NOT IN (
    SELECT id FROM (
                       SELECT id,
                              ROW_NUMBER() OVER (
                   PARTITION BY pond_id, LOWER(TRIM(species))
                   ORDER BY stocked_at ASC NULLS LAST, id ASC
               ) AS rn
                       FROM pond_stock
                   ) ranked
    WHERE rn = 1
);

CREATE UNIQUE INDEX ux_pond_stock_pond_species ON pond_stock (pond_id, LOWER(species));

ALTER TABLE mortality_record
    ADD COLUMN voided_at          TIMESTAMP,
    ADD COLUMN void_reason        VARCHAR(500),
    ADD COLUMN voided_by_user_id  UUID;

CREATE INDEX idx_mortality_pond_voided
    ON mortality_record (pond_id)
    WHERE voided_at IS NULL;

ALTER TABLE treatment ADD COLUMN species VARCHAR(50);

CREATE INDEX idx_treatment_pond_species
    ON treatment (pond_id, LOWER(species))
    WHERE species IS NOT NULL;