ALTER TABLE feed_formulation_forecast
    ADD COLUMN IF NOT EXISTS formulation_name        VARCHAR(100),
    ADD COLUMN IF NOT EXISTS production_date         DATE,
    ADD COLUMN IF NOT EXISTS computed_cp_value       NUMERIC(6, 2),
    ADD COLUMN IF NOT EXISTS growth_stages_json      TEXT,
    ADD COLUMN IF NOT EXISTS total_requirements_json TEXT,
    ADD COLUMN IF NOT EXISTS number_of_head          BIGINT,
    ADD COLUMN IF NOT EXISTS initial_weight_kg       NUMERIC(19, 4),
    ADD COLUMN IF NOT EXISTS target_weight_kg        NUMERIC(19, 4),
    ADD COLUMN IF NOT EXISTS water_temperature_c     NUMERIC(6, 2),
    ADD COLUMN IF NOT EXISTS target_cp_value         NUMERIC(6, 2),
    ADD COLUMN IF NOT EXISTS produced_formulation_id UUID,
    ADD COLUMN IF NOT EXISTS produced_batch_id       UUID;

ALTER TABLE feed_formulation_forecast_line
    ADD COLUMN IF NOT EXISTS ingredient_name   VARCHAR(120),
    ADD COLUMN IF NOT EXISTS crude_protein_pct NUMERIC(6, 2);

UPDATE feed_formulation_forecast_line l
SET ingredient_name = i.name,
    crude_protein_pct = i.crude_protein_pct
    FROM ingredient i
WHERE i.id = l.ingredient_id
  AND l.ingredient_name IS NULL;