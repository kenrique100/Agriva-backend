-- V8  Feeding: catalogue, stock, templates, forecasts, formulation,
--     production, consumption, AI forecasts

-- Ingredient catalogue
CREATE TABLE ingredient (
                            id                UUID PRIMARY KEY,
                            farm_id           UUID         NOT NULL,
                            name              VARCHAR(100) NOT NULL,
                            unit              VARCHAR(10)  NOT NULL,
                            cost_per_unit     NUMERIC(19,4),
                            currency          VARCHAR(3),
                            supplier          VARCHAR(200),
                            density_kg_per_l  NUMERIC(6,4),
                            crude_protein_pct NUMERIC(7,4),
                            category          VARCHAR(30),
                            active            BOOLEAN NOT NULL DEFAULT TRUE,
                            description       VARCHAR(500),
                            deleted_at        TIMESTAMPTZ,
                            created_by        VARCHAR(50),
                            updated_by        VARCHAR(50),
                            created_at        TIMESTAMP NOT NULL DEFAULT NOW(),
                            updated_at        TIMESTAMP NOT NULL DEFAULT NOW(),
                            version           BIGINT    NOT NULL DEFAULT 0,
                            CONSTRAINT fk_ingredient_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                            CONSTRAINT chk_ingredient_name_non_empty CHECK (LENGTH(TRIM(name)) > 0),
                            CONSTRAINT chk_ingredient_unit CHECK (unit IN ('KG','L','EACH')),
                            CONSTRAINT chk_ingredient_cost_positive CHECK (cost_per_unit IS NULL OR cost_per_unit >= 0),
                            CONSTRAINT chk_ingredient_currency CHECK (currency IS NULL OR char_length(currency) = 3),
                            CONSTRAINT chk_ingredient_cp_range CHECK (crude_protein_pct IS NULL
                                OR (crude_protein_pct >= 0 AND crude_protein_pct <= 100)),
                            CONSTRAINT chk_ingredient_category CHECK (category IS NULL OR category IN
                                                                                          ('ENERGY','PROTEIN','OILS_AND_FATS','MINERALS','AMINO_ACIDS','VITAMINS_AND_ADDITIVES','OTHER'))
);
CREATE UNIQUE INDEX ux_ingredient_farm_name_live ON ingredient (farm_id, LOWER(name)) WHERE deleted_at IS NULL;
CREATE INDEX idx_ingredient_farm_id    ON ingredient (farm_id);
CREATE INDEX idx_ingredient_cp_present ON ingredient (farm_id)
    WHERE deleted_at IS NULL AND crude_protein_pct IS NOT NULL;

CREATE TABLE ingredient_nutrient_profile (
                                             id                  UUID PRIMARY KEY,
                                             ingredient_id       UUID          NOT NULL,
                                             nutrient_code       VARCHAR(40)   NOT NULL,
                                             nutrient_value      NUMERIC(12,4) NOT NULL,
                                             unit                VARCHAR(20)   NOT NULL,
                                             verification_status VARCHAR(20)   NOT NULL DEFAULT 'ESTIMATED',
                                             source_reference    VARCHAR(255),
                                             effective_from      DATE,
                                             effective_to        DATE,
                                             CONSTRAINT fk_inp_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
                                             CONSTRAINT chk_inp_status CHECK (verification_status IN ('VERIFIED','ESTIMATED','MISSING')),
                                             CONSTRAINT chk_inp_value_non_negative CHECK (nutrient_value >= 0)
);
CREATE UNIQUE INDEX ux_inp_ingredient_nutrient ON ingredient_nutrient_profile (ingredient_id, nutrient_code);
CREATE INDEX ix_inp_code_verified ON ingredient_nutrient_profile (nutrient_code)
    WHERE verification_status = 'VERIFIED';

CREATE TABLE ingredient_applicability (
                                          id                UUID PRIMARY KEY,
                                          ingredient_id     UUID        NOT NULL,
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
                                              (min_inclusion_pct IS NULL OR max_inclusion_pct IS NULL OR min_inclusion_pct <= max_inclusion_pct))
);
CREATE INDEX ix_ia_ingredient       ON ingredient_applicability (ingredient_id);
CREATE INDEX ix_ia_consumer_species ON ingredient_applicability (consumer_type, species_code);

CREATE TABLE species_requirement_profile (
                                             id                  UUID PRIMARY KEY,
                                             consumer_type       VARCHAR(20) NOT NULL,
                                             species_code        VARCHAR(50) NOT NULL,
                                             production_type     VARCHAR(30),
                                             growth_stage        VARCHAR(30),
                                             nutrient_code       VARCHAR(40) NOT NULL,
                                             minimum_value       NUMERIC(12,4),
                                             target_value        NUMERIC(12,4),
                                             maximum_value       NUMERIC(12,4),
                                             unit                VARCHAR(20) NOT NULL,
                                             effective_from      DATE,
                                             effective_to        DATE,
                                             source_reference    VARCHAR(255),
                                             verification_status VARCHAR(20) NOT NULL DEFAULT 'ESTIMATED',
                                             CONSTRAINT chk_srp_consumer CHECK (consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER')),
                                             CONSTRAINT chk_srp_status CHECK (verification_status IN ('VERIFIED','ESTIMATED','MISSING')),
                                             CONSTRAINT chk_srp_bounds CHECK (
                                                 (minimum_value IS NULL OR minimum_value >= 0) AND
                                                 (maximum_value IS NULL OR maximum_value <= 100) AND
                                                 (minimum_value IS NULL OR target_value IS NULL OR minimum_value <= target_value) AND
                                                 (target_value IS NULL OR maximum_value IS NULL OR target_value <= maximum_value))
);
CREATE INDEX ix_srp_lookup ON species_requirement_profile
    (consumer_type, LOWER(species_code), production_type, growth_stage);
CREATE UNIQUE INDEX ux_srp_key ON species_requirement_profile (
                                                               consumer_type, LOWER(species_code),
                                                               COALESCE(production_type, ''),
                                                               COALESCE(growth_stage, ''),
                                                               nutrient_code,
                                                               COALESCE(effective_from, DATE '1900-01-01'));

-- Ingredient stock
CREATE TABLE ingredient_stock (
                                  id                  UUID PRIMARY KEY,
                                  farm_id             UUID          NOT NULL,
                                  ingredient_id       UUID          NOT NULL,
                                  quantity_on_hand    NUMERIC(19,4) NOT NULL DEFAULT 0,
                                  unit                VARCHAR(10)   NOT NULL,
                                  last_replenished_at TIMESTAMP,
                                  version             BIGINT NOT NULL DEFAULT 0,
                                  CONSTRAINT fk_ingredient_stock_farm       FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                  CONSTRAINT fk_ingredient_stock_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
                                  CONSTRAINT ux_ingredient_stock_farm_ingredient UNIQUE (farm_id, ingredient_id),
                                  CONSTRAINT chk_ingredient_stock_qty_non_negative CHECK (quantity_on_hand >= 0),
                                  CONSTRAINT chk_ingredient_stock_unit CHECK (unit IN ('KG','L','EACH'))
);
CREATE INDEX idx_ingredient_stock_ingredient ON ingredient_stock (ingredient_id);

CREATE TABLE ingredient_stock_lot (
                                      id                     UUID PRIMARY KEY,
                                      farm_id                UUID          NOT NULL,
                                      ingredient_id          UUID          NOT NULL,
                                      lot_code               VARCHAR(100)  NOT NULL,
                                      quantity_on_hand       NUMERIC(19,4) NOT NULL DEFAULT 0,
                                      quantity_reserved      NUMERIC(19,4) NOT NULL DEFAULT 0,
                                      unit                   VARCHAR(10)   NOT NULL,
                                      expiry_date            DATE,
                                      storage_location       VARCHAR(120),
                                      received_at            TIMESTAMP,
                                      supplier               VARCHAR(200),
                                      unit_cost              NUMERIC(19,4),
                                      purchase_expense_id    UUID,
                                      expense_booking_status VARCHAR(20),
                                      version                BIGINT NOT NULL DEFAULT 0,
                                      CONSTRAINT fk_isl_farm       FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                      CONSTRAINT fk_isl_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
                                      CONSTRAINT chk_isl_unit CHECK (unit IN ('KG','L','EACH')),
                                      CONSTRAINT chk_isl_qty_non_negative      CHECK (quantity_on_hand >= 0),
                                      CONSTRAINT chk_isl_reserved_non_negative CHECK (quantity_reserved >= 0)
);
CREATE UNIQUE INDEX ux_isl_farm_lot_code ON ingredient_stock_lot (farm_id, lot_code);
CREATE INDEX ix_isl_farm_ingredient ON ingredient_stock_lot (farm_id, ingredient_id);
CREATE INDEX ix_isl_fifo ON ingredient_stock_lot (farm_id, ingredient_id, expiry_date NULLS LAST)
    WHERE quantity_on_hand > 0;
CREATE INDEX ix_isl_purchase_expense ON ingredient_stock_lot (purchase_expense_id)
    WHERE purchase_expense_id IS NOT NULL;

CREATE TABLE ingredient_stock_movement (
                                           id                   UUID PRIMARY KEY,
                                           farm_id              UUID          NOT NULL,
                                           ingredient_id        UUID          NOT NULL,
                                           lot_id               UUID,
                                           movement_type        VARCHAR(40)   NOT NULL,
                                           quantity             NUMERIC(19,4) NOT NULL,
                                           unit                 VARCHAR(10)   NOT NULL,
                                           source_type          VARCHAR(40),
                                           source_id            UUID,
                                           performed_by_user_id UUID,
                                           performed_at         TIMESTAMP NOT NULL DEFAULT NOW(),
                                           notes                VARCHAR(500),
                                           CONSTRAINT fk_ism_farm       FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                           CONSTRAINT fk_ism_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
                                           CONSTRAINT fk_ism_lot        FOREIGN KEY (lot_id) REFERENCES ingredient_stock_lot (id) ON DELETE SET NULL,
                                           CONSTRAINT fk_ism_user       FOREIGN KEY (performed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                           CONSTRAINT chk_ism_type CHECK (movement_type IN (
                                                                                            'PURCHASE_RECEIPT','FARM_PRODUCE_RECEIPT','TRANSFER_IN','TRANSFER_OUT',
                                                                                            'PRODUCTION_CONSUMPTION','ADJUSTMENT_IN','ADJUSTMENT_OUT',
                                                                                            'WASTE','EXPIRED','RESERVATION','RESERVATION_RELEASE')),
                                           CONSTRAINT chk_ism_qty_positive CHECK (quantity > 0)
);
CREATE INDEX ix_ism_farm_ingredient ON ingredient_stock_movement (farm_id, ingredient_id, performed_at DESC);
CREATE INDEX ix_ism_lot    ON ingredient_stock_movement (lot_id) WHERE lot_id IS NOT NULL;
CREATE INDEX ix_ism_source ON ingredient_stock_movement (source_type, source_id) WHERE source_type IS NOT NULL;

CREATE TABLE ingredient_stock_adjustment (
                                             id                   UUID PRIMARY KEY,
                                             farm_id              UUID          NOT NULL,
                                             ingredient_id        UUID          NOT NULL,
                                             previous_quantity    NUMERIC(19,4) NOT NULL,
                                             new_quantity         NUMERIC(19,4) NOT NULL,
                                             delta                NUMERIC(19,4) NOT NULL,
                                             unit                 VARCHAR(10)   NOT NULL,
                                             reason               VARCHAR(500)  NOT NULL,
                                             adjustment_type      VARCHAR(20)   NOT NULL,
                                             performed_by_user_id UUID,
                                             performed_at         TIMESTAMP     NOT NULL,
                                             CONSTRAINT chk_isa_adjustment_type CHECK (adjustment_type IN ('ABSOLUTE_SET','DELTA','WRITEOFF'))
);
CREATE INDEX ix_isa_farm_ingredient ON ingredient_stock_adjustment (farm_id, ingredient_id);
CREATE INDEX ix_isa_performed_at    ON ingredient_stock_adjustment (performed_at DESC);

-- Formulation templates
CREATE TABLE formulation_template (
                                      id             UUID PRIMARY KEY,
                                      farm_id        UUID,
                                      name           VARCHAR(100) NOT NULL,
                                      target_species VARCHAR(50),
                                      description    VARCHAR(500),
                                      deleted_at     TIMESTAMPTZ,
                                      created_by     VARCHAR(50),
                                      updated_by     VARCHAR(50),
                                      created_at     TIMESTAMP NOT NULL DEFAULT NOW(),
                                      updated_at     TIMESTAMP NOT NULL DEFAULT NOW(),
                                      version        BIGINT    NOT NULL DEFAULT 0,
                                      CONSTRAINT fk_formulation_template_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX ux_ft_farm_name_live ON formulation_template (farm_id, LOWER(name))
    WHERE farm_id IS NOT NULL AND deleted_at IS NULL;
CREATE UNIQUE INDEX ux_ft_system_name_live ON formulation_template (LOWER(name))
    WHERE farm_id IS NULL AND deleted_at IS NULL;
CREATE INDEX idx_ft_farm_id ON formulation_template (farm_id);

CREATE TABLE formulation_template_line (
                                           id                UUID PRIMARY KEY,
                                           template_id       UUID         NOT NULL,
                                           ingredient_name   VARCHAR(100) NOT NULL,
                                           percentage        NUMERIC(7,4) NOT NULL,
                                           crude_protein_pct NUMERIC(7,4),
                                           CONSTRAINT fk_ftl_template FOREIGN KEY (template_id) REFERENCES formulation_template (id) ON DELETE CASCADE,
                                           CONSTRAINT chk_ftl_percentage CHECK (percentage > 0 AND percentage <= 100)
);
CREATE INDEX idx_ftl_template ON formulation_template_line (template_id);
COMMENT ON COLUMN formulation_template_line.crude_protein_pct IS
    'Optional per-line crude-protein % for this template line. NULL = fall back to FeedCpProperties resolver at compute time.';

-- Demand forecast
CREATE TABLE demand_forecast (
                                 id                     UUID PRIMARY KEY,
                                 farm_id                UUID        NOT NULL,
                                 consumer_type          VARCHAR(20),
                                 pond_id                UUID,
                                 house_id               UUID,
                                 fishery_batch_id       UUID,
                                 species                VARCHAR(50) NOT NULL,
                                 production_type        VARCHAR(30),
                                 growth_stage           VARCHAR(30),
                                 number_of_head         BIGINT        NOT NULL,
                                 initial_weight_kg      NUMERIC(19,4) NOT NULL,
                                 target_weight_kg       NUMERIC(19,4) NOT NULL,
                                 water_temperature_c    NUMERIC(6,2),
                                 target_cp_value        NUMERIC(6,2),
                                 formula_template_id    UUID,
                                 total_feed_kg          NUMERIC(19,4) NOT NULL,
                                 total_days             INT           NOT NULL,
                                 average_daily_feed_kg  NUMERIC(19,4) NOT NULL,
                                 algorithm_version      VARCHAR(50)   NOT NULL,
                                 computed_cp_value      NUMERIC(6,2),
                                 nutrient_summary_json  TEXT,
                                 forecast_period_days   INT,
                                 assumptions_json       TEXT,
                                 weekly_breakdown_json  TEXT,
                                 monthly_breakdown_json TEXT,
                                 feed_shortage_flag     BOOLEAN NOT NULL DEFAULT FALSE,
                                 estimated_available_kg NUMERIC(19,4),
                                 created_by_user_id     UUID,
                                 deleted_at             TIMESTAMPTZ,
                                 created_by             VARCHAR(50),
                                 updated_by             VARCHAR(50),
                                 created_at             TIMESTAMP NOT NULL DEFAULT NOW(),
                                 updated_at             TIMESTAMP NOT NULL DEFAULT NOW(),
                                 version                BIGINT    NOT NULL DEFAULT 0,
                                 CONSTRAINT fk_df_farm     FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                 CONSTRAINT fk_df_template FOREIGN KEY (formula_template_id) REFERENCES formulation_template (id) ON DELETE SET NULL,
                                 CONSTRAINT fk_df_creator  FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                 CONSTRAINT fk_forecast_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE SET NULL,
                                 CONSTRAINT fk_demand_forecast_fishery_batch FOREIGN KEY (fishery_batch_id)
                                     REFERENCES fishery_batch (id) ON DELETE SET NULL,
                                 CONSTRAINT chk_df_consumer_type CHECK (consumer_type IS NULL
                                     OR consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER')),
                                 CONSTRAINT chk_df_head_positive           CHECK (number_of_head > 0),
                                 CONSTRAINT chk_df_weights_positive        CHECK (initial_weight_kg > 0 AND target_weight_kg > initial_weight_kg),
                                 CONSTRAINT chk_df_total_feed_non_negative CHECK (total_feed_kg >= 0),
                                 CONSTRAINT chk_df_total_days_positive     CHECK (total_days > 0),
                                 CONSTRAINT chk_df_computed_cp_range       CHECK (computed_cp_value IS NULL
                                     OR (computed_cp_value >= 0 AND computed_cp_value <= 100))
);
CREATE INDEX idx_df_farm          ON demand_forecast (farm_id);
CREATE INDEX idx_df_farm_created  ON demand_forecast (farm_id, created_at DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_df_species       ON demand_forecast (farm_id, species)         WHERE deleted_at IS NULL;
CREATE INDEX idx_forecast_pond_id ON demand_forecast (pond_id) WHERE pond_id IS NOT NULL AND deleted_at IS NULL;
CREATE INDEX ix_df_consumer_species ON demand_forecast (farm_id, consumer_type, LOWER(species))
    WHERE deleted_at IS NULL;
CREATE INDEX ix_df_shortage ON demand_forecast (farm_id, feed_shortage_flag)
    WHERE deleted_at IS NULL AND feed_shortage_flag = TRUE;
CREATE INDEX ix_df_house ON demand_forecast (farm_id, house_id)
    WHERE deleted_at IS NULL AND house_id IS NOT NULL;

CREATE TABLE demand_forecast_stage (
                                       id                        UUID PRIMARY KEY,
                                       forecast_id               UUID          NOT NULL,
                                       stage_index               INT           NOT NULL,
                                       stage_name                VARCHAR(30)   NOT NULL,
                                       start_weight_kg           NUMERIC(19,4) NOT NULL,
                                       end_weight_kg             NUMERIC(19,4) NOT NULL,
                                       days_in_stage             INT           NOT NULL,
                                       feed_consumed_kg          NUMERIC(19,4) NOT NULL,
                                       daily_feed_requirement_kg NUMERIC(19,4) NOT NULL,
                                       feeding_times_per_day     INT           NOT NULL,
                                       CONSTRAINT fk_dfs_forecast FOREIGN KEY (forecast_id) REFERENCES demand_forecast (id) ON DELETE CASCADE,
                                       CONSTRAINT ux_dfs_forecast_index UNIQUE (forecast_id, stage_index),
                                       CONSTRAINT chk_dfs_days_positive     CHECK (days_in_stage > 0),
                                       CONSTRAINT chk_dfs_feed_non_negative CHECK (feed_consumed_kg >= 0)
);

-- Formulation
CREATE TABLE formulation (
                             id                    UUID PRIMARY KEY,
                             farm_id               UUID          NOT NULL,
                             name                  VARCHAR(100)  NOT NULL,
                             target_species        VARCHAR(50)   NOT NULL,
                             mode                  VARCHAR(20)   NOT NULL,
                             target_quantity_kg    NUMERIC(19,4) NOT NULL,
                             target_cp_value       NUMERIC(6,2),
                             formula_template_id   UUID,
                             forecast_id           UUID,
                             total_kg              NUMERIC(19,4) NOT NULL,
                             total_cost            NUMERIC(19,4),
                             algorithm_version     VARCHAR(50)   NOT NULL,
                             nutrient_summary_json TEXT,
                             computed_cp_value     NUMERIC(6,2),
                             expense_submission_id UUID,
                             created_by_user_id    UUID,
                             deleted_at            TIMESTAMPTZ,
                             created_by            VARCHAR(50),
                             updated_by            VARCHAR(50),
                             created_at            TIMESTAMP NOT NULL DEFAULT NOW(),
                             updated_at            TIMESTAMP NOT NULL DEFAULT NOW(),
                             version               BIGINT    NOT NULL DEFAULT 0,
                             CONSTRAINT fk_formulation_farm     FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                             CONSTRAINT fk_formulation_template FOREIGN KEY (formula_template_id) REFERENCES formulation_template (id) ON DELETE SET NULL,
                             CONSTRAINT fk_formulation_creator  FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                             CONSTRAINT fk_formulation_forecast FOREIGN KEY (forecast_id) REFERENCES demand_forecast (id) ON DELETE RESTRICT,
                             CONSTRAINT chk_formulation_mode      CHECK (mode IN ('ALGORITHM','CUSTOM')),
                             CONSTRAINT chk_formulation_target_kg CHECK (target_quantity_kg > 0),
                             CONSTRAINT chk_formulation_total_kg  CHECK (total_kg >= 0),
                             CONSTRAINT chk_formulation_computed_cp_range CHECK (computed_cp_value IS NULL
                                 OR (computed_cp_value >= 0 AND computed_cp_value <= 100))
);
COMMENT ON CONSTRAINT fk_formulation_forecast ON formulation IS
    'ON DELETE RESTRICT is intentional. Deleting a referenced forecast would orphan the formulation and its production batch. Application-layer guard: ForecastServiceImpl.assertForecastNotReferenced. Do not change to SET NULL — the forecast params are the recipe audit trail.';
CREATE INDEX idx_formulation_farm    ON formulation (farm_id);
CREATE INDEX idx_formulation_created ON formulation (farm_id, created_at DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_formulation_expense_sub ON formulation (expense_submission_id)
    WHERE expense_submission_id IS NOT NULL;
CREATE INDEX ix_formulation_forecast_id ON formulation (forecast_id) WHERE forecast_id IS NOT NULL;
-- Name is referenced by FormulationServiceImpl.
CREATE UNIQUE INDEX ux_formulation_farm_name_live ON formulation (farm_id, LOWER(name)) WHERE deleted_at IS NULL;

CREATE TABLE formulation_line (
                                  id                     UUID PRIMARY KEY,
                                  formulation_id         UUID          NOT NULL,
                                  ingredient_id          UUID          NOT NULL,
                                  ingredient_name        VARCHAR(100)  NOT NULL,
                                  quantity_in_stock_unit NUMERIC(19,4) NOT NULL,
                                  percentage             NUMERIC(7,4),
                                  unit_cost              NUMERIC(19,4),
                                  line_cost              NUMERIC(19,4),
                                  crude_protein_pct      NUMERIC(7,4),
                                  CONSTRAINT fk_formulation_line_formulation FOREIGN KEY (formulation_id) REFERENCES formulation (id) ON DELETE CASCADE,
                                  CONSTRAINT fk_formulation_line_ingredient  FOREIGN KEY (ingredient_id)  REFERENCES ingredient (id)  ON DELETE CASCADE,
                                  CONSTRAINT ux_formulation_line_ingredient  UNIQUE (formulation_id, ingredient_id),
                                  CONSTRAINT chk_formulation_line_qty CHECK (quantity_in_stock_unit > 0),
                                  CONSTRAINT chk_formulation_line_cp_range CHECK (crude_protein_pct IS NULL
                                      OR (crude_protein_pct >= 0 AND crude_protein_pct <= 100))
);
CREATE INDEX idx_formulation_line_ingredient ON formulation_line (ingredient_id);

-- Production and feed store
CREATE TABLE feed_batch (
                            id                    UUID PRIMARY KEY,
                            farm_id               UUID          NOT NULL,
                            formulation_id        UUID          NOT NULL,
                            forecast_id           UUID,
                            formulation_name      VARCHAR(100)  NOT NULL,
                            produced_kg           NUMERIC(19,4) NOT NULL,
                            bag_size_kg           NUMERIC(10,4) NOT NULL,
                            number_of_bags        INT           NOT NULL,
                            bulk_remainder_kg     NUMERIC(19,4) NOT NULL,
                            cost_total            NUMERIC(19,4),
                            production_date       DATE          NOT NULL,
                            notes                 VARCHAR(500),
                            idempotency_key       VARCHAR(100),
                            lot_code              VARCHAR(100),
                            remaining_quantity_kg NUMERIC(19,4),
                            reserved_quantity_kg  NUMERIC(19,4) NOT NULL DEFAULT 0,
                            expiry_date           DATE,
                            quality_status        VARCHAR(20)   NOT NULL DEFAULT 'OK',
                            storage_location      VARCHAR(120),
                            production_status     VARCHAR(20)   NOT NULL DEFAULT 'AVAILABLE',
                            created_by_user_id    UUID,
                            created_at            TIMESTAMP NOT NULL DEFAULT NOW(),
                            version               BIGINT    NOT NULL DEFAULT 0,
                            CONSTRAINT fk_feed_batch_farm        FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                            CONSTRAINT fk_feed_batch_formulation FOREIGN KEY (formulation_id) REFERENCES formulation (id) ON DELETE CASCADE,
                            CONSTRAINT fk_feed_batch_creator     FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                            CONSTRAINT chk_feed_batch_produced_positive      CHECK (produced_kg > 0),
                            CONSTRAINT chk_feed_batch_bag_size_positive      CHECK (bag_size_kg > 0),
                            CONSTRAINT chk_feed_batch_num_bags_non_negative  CHECK (number_of_bags >= 0),
                            CONSTRAINT chk_feed_batch_remainder_non_negative CHECK (bulk_remainder_kg >= 0),
                            CONSTRAINT chk_feed_batch_remainder_lt_bag_size  CHECK (bulk_remainder_kg < bag_size_kg),
                            CONSTRAINT chk_feed_batch_quality CHECK (quality_status IN ('OK','DAMAGED','QUARANTINED','EXPIRED')),
                            CONSTRAINT chk_feed_batch_production_status CHECK (production_status IN
                                                                               ('AVAILABLE','DEPLETED','EXPIRED','DISCARDED'))
);
CREATE INDEX idx_feed_batch_farm_date_desc    ON feed_batch (farm_id, production_date DESC);
CREATE INDEX idx_feed_batch_formulation_id    ON feed_batch (formulation_id);
CREATE INDEX idx_feed_batch_farm_created_desc ON feed_batch (farm_id, created_at DESC);
-- Name is referenced by ProductionServiceImpl.
CREATE UNIQUE INDEX ux_feed_batch_idempotency ON feed_batch (farm_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE UNIQUE INDEX ux_feed_batch_farm_lot ON feed_batch (farm_id, lot_code) WHERE lot_code IS NOT NULL;
CREATE INDEX ix_feed_batch_fifo ON feed_batch (farm_id, expiry_date NULLS LAST, production_date, created_at)
    WHERE remaining_quantity_kg IS NOT NULL AND remaining_quantity_kg > 0;
CREATE INDEX ix_feed_batch_expired ON feed_batch (farm_id, expiry_date)
    WHERE expiry_date IS NOT NULL AND remaining_quantity_kg > 0;

CREATE TABLE farm_feed_store (
                                 id                  UUID PRIMARY KEY,
                                 farm_id             UUID          NOT NULL,
                                 quantity_on_hand_kg NUMERIC(19,4) NOT NULL DEFAULT 0,
                                 version             BIGINT    NOT NULL DEFAULT 0,
                                 created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                                 updated_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                                 CONSTRAINT fk_farm_feed_store_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                 CONSTRAINT ux_farm_feed_store_farm UNIQUE (farm_id),
                                 CONSTRAINT chk_farm_feed_store_qty_non_negative CHECK (quantity_on_hand_kg >= 0)
);

CREATE TABLE feed_store_adjustment (
                                       id                   UUID PRIMARY KEY,
                                       farm_id              UUID          NOT NULL,
                                       previous_quantity_kg NUMERIC(19,4) NOT NULL,
                                       new_quantity_kg      NUMERIC(19,4) NOT NULL,
                                       delta_kg             NUMERIC(19,4) NOT NULL,
                                       reason               VARCHAR(500)  NOT NULL,
                                       adjustment_type      VARCHAR(20)   NOT NULL,
                                       performed_by_user_id UUID,
                                       performed_at         TIMESTAMP     NOT NULL,
                                       CONSTRAINT chk_fsa_adjustment_type CHECK (adjustment_type IN ('ABSOLUTE_SET','DELTA','WRITEOFF'))
);
CREATE INDEX ix_fsa_farm         ON feed_store_adjustment (farm_id);
CREATE INDEX ix_fsa_performed_at ON feed_store_adjustment (performed_at DESC);

CREATE TABLE feed_store_movement (
                                     id                   UUID PRIMARY KEY,
                                     farm_id              UUID          NOT NULL,
                                     feed_batch_id        UUID,
                                     movement_type        VARCHAR(40)   NOT NULL,
                                     quantity_kg          NUMERIC(19,4) NOT NULL,
                                     source_type          VARCHAR(40),
                                     source_id            UUID,
                                     performed_by_user_id UUID,
                                     performed_at         TIMESTAMP NOT NULL DEFAULT NOW(),
                                     notes                VARCHAR(500),
                                     CONSTRAINT fk_fsm_farm  FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                     CONSTRAINT fk_fsm_batch FOREIGN KEY (feed_batch_id) REFERENCES feed_batch (id) ON DELETE SET NULL,
                                     CONSTRAINT fk_fsm_user  FOREIGN KEY (performed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                     CONSTRAINT chk_fsm_type CHECK (movement_type IN (
                                                                                      'RECEIPT','CONSUMPTION','ADJUSTMENT_IN','ADJUSTMENT_OUT',
                                                                                      'WASTE','EXPIRED','TRANSFER_IN','TRANSFER_OUT')),
                                     CONSTRAINT chk_fsm_qty_positive CHECK (quantity_kg > 0)
);
CREATE INDEX ix_fsm_farm_date ON feed_store_movement (farm_id, performed_at DESC);
CREATE INDEX ix_fsm_batch     ON feed_store_movement (feed_batch_id) WHERE feed_batch_id IS NOT NULL;
CREATE INDEX ix_fsm_source    ON feed_store_movement (source_type, source_id) WHERE source_type IS NOT NULL;

-- Consumption
CREATE TABLE feeding_event (
                               id                    UUID PRIMARY KEY,
                               farm_id               UUID         NOT NULL,
                               consumer_type         VARCHAR(20)  NOT NULL,
                               consumer_id           UUID         NOT NULL,
                               consumer_display_name VARCHAR(200) NOT NULL,
                               consumer_headcount    BIGINT       NOT NULL,
                               consumer_stage        VARCHAR(30),
                               fishery_batch_id      UUID,
                               feed_batch_id         UUID,
                               quantity_kg           NUMERIC(19,4) NOT NULL,
                               fed_at                DATE          NOT NULL,
                               notes                 VARCHAR(500),
                               created_by_user_id    UUID,
                               created_at            TIMESTAMP NOT NULL DEFAULT NOW(),
                               CONSTRAINT fk_feeding_event_farm    FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                               CONSTRAINT fk_feeding_event_batch   FOREIGN KEY (feed_batch_id) REFERENCES feed_batch (id) ON DELETE SET NULL,
                               CONSTRAINT fk_feeding_event_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                               CONSTRAINT fk_feeding_event_fishery_batch FOREIGN KEY (fishery_batch_id)
                                   REFERENCES fishery_batch (id) ON DELETE SET NULL,
                               CONSTRAINT chk_feeding_event_consumer_type CHECK (consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER')),
                               CONSTRAINT chk_feeding_event_qty_positive           CHECK (quantity_kg > 0),
                               CONSTRAINT chk_feeding_event_headcount_non_negative CHECK (consumer_headcount >= 0)
);
CREATE INDEX idx_feeding_event_farm_date_desc    ON feeding_event (farm_id, fed_at DESC);
CREATE INDEX idx_feeding_event_consumer          ON feeding_event (farm_id, consumer_type, consumer_id);
CREATE INDEX idx_feeding_event_farm_created_desc ON feeding_event (farm_id, created_at DESC);

-- AI formulation forecasts
CREATE TABLE feed_formulation_forecast (
                                           id                  UUID PRIMARY KEY,
                                           farm_id             UUID          NOT NULL,
                                           consumer_type       VARCHAR(20)   NOT NULL,
                                           cohort_id           UUID,
                                           species             VARCHAR(50)   NOT NULL,
                                           production_type     VARCHAR(30),
                                           growth_stage        VARCHAR(30),
                                           target_quantity_kg  NUMERIC(19,4) NOT NULL,
                                           provider            VARCHAR(40)   NOT NULL,
                                           model               VARCHAR(60)   NOT NULL,
                                           prompt_version      VARCHAR(20)   NOT NULL,
                                           status              VARCHAR(20)   NOT NULL,
                                           request_snapshot    TEXT,
                                           response_snapshot   TEXT,
                                           validation_result   TEXT,
                                           error_details       TEXT,
                                           reject_reason       VARCHAR(500),
                                           retry_count         INTEGER NOT NULL DEFAULT 0,
                                           created_by_user_id  UUID,
                                           generated_at        TIMESTAMP,
                                           approved_by_user_id UUID,
                                           approved_at         TIMESTAMP,
                                           deleted_at          TIMESTAMPTZ,
                                           created_by          VARCHAR(50),
                                           updated_by          VARCHAR(50),
                                           created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                                           updated_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                                           version             BIGINT    NOT NULL DEFAULT 0,
                                           CONSTRAINT fk_fff_farm     FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                           CONSTRAINT fk_fff_creator  FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                           CONSTRAINT fk_fff_approver FOREIGN KEY (approved_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                           CONSTRAINT chk_fff_consumer_type CHECK (consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER')),
                                           CONSTRAINT chk_fff_status CHECK (status IN
                                                                            ('PENDING','PROCESSING','GENERATED','VALIDATED','APPROVED','REJECTED','FAILED','PRODUCED')),
                                           CONSTRAINT chk_fff_target_positive CHECK (target_quantity_kg > 0),
                                           CONSTRAINT chk_fff_retry_count_non_negative CHECK (retry_count >= 0)
);
CREATE INDEX idx_fff_farm         ON feed_formulation_forecast (farm_id);
CREATE INDEX idx_fff_farm_status  ON feed_formulation_forecast (farm_id, status) WHERE deleted_at IS NULL;
CREATE INDEX idx_fff_farm_created ON feed_formulation_forecast (farm_id, created_at DESC) WHERE deleted_at IS NULL;
CREATE INDEX ix_fff_farm_retries  ON feed_formulation_forecast (farm_id, retry_count)
    WHERE deleted_at IS NULL AND retry_count > 0;

CREATE TABLE feed_formulation_forecast_line (
                                                id                     UUID PRIMARY KEY,
                                                forecast_id            UUID         NOT NULL,
                                                ingredient_id          UUID         NOT NULL,
                                                inclusion_percent      NUMERIC(7,4) NOT NULL,
                                                calculated_quantity_kg NUMERIC(19,4),
                                                ai_explanation         TEXT,
                                                CONSTRAINT fk_fffl_forecast   FOREIGN KEY (forecast_id) REFERENCES feed_formulation_forecast (id) ON DELETE CASCADE,
                                                CONSTRAINT fk_fffl_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
                                                CONSTRAINT chk_fffl_percent CHECK (inclusion_percent > 0 AND inclusion_percent <= 100)
);
CREATE INDEX idx_fffl_forecast   ON feed_formulation_forecast_line (forecast_id);
CREATE INDEX idx_fffl_ingredient ON feed_formulation_forecast_line (ingredient_id);