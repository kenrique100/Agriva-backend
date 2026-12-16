-- V3  Fishery operations, water quality, equipment
--     (harvest and cost booking live in V5 because they depend on finance)

CREATE TABLE ponds (
                       id                 UUID PRIMARY KEY,
                       farm_id            UUID         NOT NULL,
                       name               VARCHAR(100) NOT NULL,
                       pond_type          VARCHAR(30),
                       location           VARCHAR(255),
                       surface_area_m2    NUMERIC(12,2),
                       depth_m            NUMERIC(6,2),
                       active             BOOLEAN NOT NULL DEFAULT TRUE,
                       created_by_user_id UUID,
                       deleted_at         TIMESTAMPTZ,
                       created_by         VARCHAR(50),
                       updated_by         VARCHAR(50),
                       created_at         TIMESTAMP NOT NULL DEFAULT NOW(),
                       updated_at         TIMESTAMP NOT NULL DEFAULT NOW(),
                       version            BIGINT    NOT NULL DEFAULT 0,
                       CONSTRAINT fk_ponds_farm    FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                       CONSTRAINT fk_ponds_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                       CONSTRAINT chk_ponds_name_non_empty   CHECK (LENGTH(TRIM(name)) > 0),
                       CONSTRAINT chk_ponds_surface_positive CHECK (surface_area_m2 IS NULL OR surface_area_m2 > 0),
                       CONSTRAINT chk_ponds_depth_positive   CHECK (depth_m IS NULL OR depth_m > 0)
);
CREATE UNIQUE INDEX ux_ponds_farm_name_live ON ponds (farm_id, LOWER(name)) WHERE deleted_at IS NULL;
CREATE INDEX idx_ponds_farm_id     ON ponds (farm_id);
CREATE INDEX idx_ponds_farm_active ON ponds (farm_id, active)    WHERE deleted_at IS NULL;
CREATE INDEX idx_ponds_farm_type   ON ponds (farm_id, pond_type) WHERE deleted_at IS NULL;

CREATE TABLE pond_stock (
                            id               UUID PRIMARY KEY,
                            pond_id          UUID        NOT NULL,
                            species          VARCHAR(50) NOT NULL,
                            quantity         BIGINT      NOT NULL,
                            average_weight_g NUMERIC(12,2),
                            stage            VARCHAR(30),
                            stocked_at       DATE,
                            version          BIGINT NOT NULL DEFAULT 0,
                            CONSTRAINT fk_pond_stock_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE,
                            CONSTRAINT chk_pond_stock_quantity_non_negative CHECK (quantity >= 0),
                            CONSTRAINT chk_pond_stock_weight_non_negative   CHECK (average_weight_g IS NULL OR average_weight_g >= 0)
);
CREATE UNIQUE INDEX ux_pond_stock_pond_species ON pond_stock (pond_id, LOWER(species));

CREATE TABLE fishery_batch (
                               id                    UUID PRIMARY KEY,
                               farm_id               UUID        NOT NULL,
                               pond_id               UUID        NOT NULL,
                               species               VARCHAR(50) NOT NULL,
                               initial_head_count    BIGINT      NOT NULL,
                               current_head_count    BIGINT      NOT NULL,
                               start_date            DATE        NOT NULL,
                               expected_harvest_date DATE,
                               status                VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                               created_at            TIMESTAMP   NOT NULL DEFAULT NOW(),
                               CONSTRAINT fk_fb_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                               CONSTRAINT fk_fb_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE,
                               CONSTRAINT chk_fb_head_counts_non_negative CHECK (current_head_count >= 0 AND initial_head_count >= 0)
);

CREATE TABLE pond_stock_movement (
                                     id                 UUID PRIMARY KEY,
                                     farm_id            UUID        NOT NULL,
                                     pond_id            UUID        NOT NULL,
                                     species            VARCHAR(50) NOT NULL,
                                     movement_type      VARCHAR(20) NOT NULL,
                                     quantity_delta     BIGINT      NOT NULL,
                                     average_weight_g   NUMERIC(12,2),
                                     total_weight_kg    NUMERIC(14,3),
                                     occurred_on        DATE        NOT NULL,
                                     batch_id           UUID,
                                     related_pond_id    UUID,
                                     related_record_id  UUID,
                                     reason             VARCHAR(500),
                                     created_by_user_id UUID,
                                     created_at         TIMESTAMP NOT NULL DEFAULT NOW(),
                                     CONSTRAINT fk_psm_farm    FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                     CONSTRAINT fk_psm_pond    FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE,
                                     CONSTRAINT fk_psm_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                     CONSTRAINT chk_psm_type CHECK (movement_type IN
                                                                    ('STOCKING','MORTALITY','HARVEST','TRANSFER_IN','TRANSFER_OUT','ADJUSTMENT','VOID'))
);
CREATE INDEX idx_psm_pond_date         ON pond_stock_movement (pond_id, occurred_on DESC);
CREATE INDEX idx_psm_farm_type_date    ON pond_stock_movement (farm_id, movement_type, occurred_on DESC);
CREATE INDEX idx_psm_batch             ON pond_stock_movement (batch_id) WHERE batch_id IS NOT NULL;
CREATE INDEX idx_psm_pond_species_date ON pond_stock_movement (pond_id, LOWER(species), occurred_on);

CREATE TABLE treatment (
                           id                      UUID PRIMARY KEY,
                           farm_id                 UUID          NOT NULL,
                           pond_id                 UUID          NOT NULL,
                           species                 VARCHAR(50),
                           medication_name         VARCHAR(100)  NOT NULL,
                           dosage                  NUMERIC(19,4) NOT NULL,
                           dosage_unit             VARCHAR(20)   NOT NULL,
                           administered_at         DATE          NOT NULL,
                           withdrawal_days         INT,
                           administered_by_user_id UUID,
                           notes                   VARCHAR(500),
                           voided_at               TIMESTAMP,
                           void_reason             VARCHAR(500),
                           voided_by_user_id       UUID,
                           created_at              TIMESTAMP NOT NULL DEFAULT NOW(),
                           CONSTRAINT fk_treatment_farm   FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                           CONSTRAINT fk_treatment_pond   FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE,
                           CONSTRAINT fk_treatment_user   FOREIGN KEY (administered_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                           CONSTRAINT fk_treatment_voider FOREIGN KEY (voided_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                           CONSTRAINT chk_treatment_dosage_positive         CHECK (dosage > 0),
                           CONSTRAINT chk_treatment_withdrawal_non_negative CHECK (withdrawal_days IS NULL OR withdrawal_days >= 0)
);
CREATE INDEX idx_treatment_farm           ON treatment (farm_id);
CREATE INDEX idx_treatment_pond_date_desc ON treatment (pond_id, administered_at DESC);
CREATE INDEX idx_treatment_pond_species   ON treatment (pond_id, LOWER(species)) WHERE species IS NOT NULL;
CREATE INDEX idx_treatment_pond_species_live ON treatment (pond_id, LOWER(species)) WHERE voided_at IS NULL;

CREATE TABLE mortality_record (
                                  id                  UUID PRIMARY KEY,
                                  farm_id             UUID        NOT NULL,
                                  pond_id             UUID        NOT NULL,
                                  species             VARCHAR(50) NOT NULL,
                                  quantity            BIGINT      NOT NULL,
                                  recorded_at         DATE        NOT NULL,
                                  suspected_cause     VARCHAR(500),
                                  recorded_by_user_id UUID,
                                  voided_at           TIMESTAMP,
                                  void_reason         VARCHAR(500),
                                  voided_by_user_id   UUID,
                                  created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                                  CONSTRAINT fk_mortality_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                  CONSTRAINT fk_mortality_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE,
                                  CONSTRAINT fk_mortality_user FOREIGN KEY (recorded_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                  CONSTRAINT chk_mortality_qty_positive CHECK (quantity > 0)
);
CREATE INDEX idx_mortality_farm           ON mortality_record (farm_id);
CREATE INDEX idx_mortality_pond_date_desc ON mortality_record (pond_id, recorded_at DESC);
CREATE INDEX idx_mortality_pond_voided    ON mortality_record (pond_id) WHERE voided_at IS NULL;

CREATE TABLE growth_sample (
                               id                  UUID PRIMARY KEY,
                               farm_id             UUID          NOT NULL,
                               pond_id             UUID          NOT NULL,
                               species             VARCHAR(50)   NOT NULL,
                               average_weight_g    NUMERIC(12,2) NOT NULL,
                               sample_size         INT           NOT NULL,
                               sampled_at          DATE          NOT NULL,
                               recorded_by_user_id UUID,
                               created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
                               CONSTRAINT fk_growth_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                               CONSTRAINT fk_growth_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE,
                               CONSTRAINT fk_growth_user FOREIGN KEY (recorded_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                               CONSTRAINT chk_growth_weight_positive      CHECK (average_weight_g > 0),
                               CONSTRAINT chk_growth_sample_size_positive CHECK (sample_size > 0)
);
CREATE INDEX idx_growth_farm ON growth_sample (farm_id);
CREATE INDEX idx_growth_pond_species_date_desc ON growth_sample (pond_id, species, sampled_at DESC);

-- Water quality
CREATE TABLE water_threshold (
                                 id           UUID PRIMARY KEY,
                                 farm_id      UUID,
                                 species      VARCHAR(50) NOT NULL DEFAULT 'TILAPIA',
                                 stage        VARCHAR(30) NOT NULL DEFAULT 'ALL',
                                 parameter    VARCHAR(40) NOT NULL,
                                 optimal_min  NUMERIC(10,4),
                                 optimal_max  NUMERIC(10,4),
                                 warning_min  NUMERIC(10,4),
                                 warning_max  NUMERIC(10,4),
                                 critical_min NUMERIC(10,4),
                                 critical_max NUMERIC(10,4),
                                 unit         VARCHAR(20),
                                 needs_review BOOLEAN NOT NULL DEFAULT FALSE,
                                 created_at   TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_water_threshold_lookup ON water_threshold (species, stage, parameter);
CREATE UNIQUE INDEX ux_water_threshold_farm_species_stage_param
    ON water_threshold (
                        COALESCE(farm_id, '00000000-0000-0000-0000-000000000000'::UUID),
                        species, stage, parameter);

CREATE TABLE water_reading (
                               id                    UUID PRIMARY KEY,
                               farm_id               UUID        NOT NULL,
                               pond_id               UUID        NOT NULL,
                               measured_at           TIMESTAMPTZ NOT NULL,
                               session               VARCHAR(20) NOT NULL DEFAULT 'MORNING',
                               source                VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
                               temperature_c         NUMERIC(10,4),
                               dissolved_oxygen_mg_l NUMERIC(10,4),
                               ph                    NUMERIC(10,4),
                               ammonia_mg_l          NUMERIC(10,4),
                               nitrite_mg_l          NUMERIC(10,4),
                               nitrate_mg_l          NUMERIC(10,4),
                               alkalinity_mg_l       NUMERIC(10,4),
                               hardness_mg_l         NUMERIC(10,4),
                               salinity_ppt          NUMERIC(10,4),
                               turbidity_ntu         NUMERIC(10,4),
                               status                VARCHAR(20),
                               notes                 VARCHAR(500),
                               voided_at             TIMESTAMPTZ,
                               void_reason           VARCHAR(500),
                               created_by_user_id    UUID,
                               created_at            TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
                               CONSTRAINT fk_water_reading_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                               CONSTRAINT fk_water_reading_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE
);
CREATE INDEX idx_water_reading_pond_time ON water_reading (pond_id, measured_at DESC);

CREATE TABLE water_treatment (
                                 id                  UUID PRIMARY KEY,
                                 farm_id             UUID        NOT NULL,
                                 pond_id             UUID        NOT NULL,
                                 treatment_type      VARCHAR(40) NOT NULL,
                                 product_name        VARCHAR(120),
                                 dose                NUMERIC(10,4),
                                 dose_unit           VARCHAR(20),
                                 purpose             VARCHAR(200),
                                 applied_at          TIMESTAMPTZ NOT NULL,
                                 withdrawal_days     INT,
                                 cost_amount         NUMERIC(19,4),
                                 cost_currency       VARCHAR(3),
                                 cost_booking_status VARCHAR(20),
                                 voided_at           TIMESTAMPTZ,
                                 void_reason         VARCHAR(500),
                                 applied_by_user_id  UUID,
                                 created_at          TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
                                 CONSTRAINT fk_water_treatment_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                 CONSTRAINT fk_water_treatment_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE
);
CREATE INDEX idx_water_treatment_pond ON water_treatment (pond_id, applied_at DESC);

CREATE TABLE water_monitoring_plan (
                                       id                UUID PRIMARY KEY,
                                       farm_id           UUID        NOT NULL,
                                       pond_id           UUID        NOT NULL,
                                       session           VARCHAR(20) NOT NULL,
                                       frequency_per_day INT         NOT NULL DEFAULT 2,
                                       parameters_csv    VARCHAR(500),
                                       active            BOOLEAN DEFAULT TRUE,
                                       created_at        TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
                                       CONSTRAINT fk_water_plan_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                       CONSTRAINT fk_water_plan_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE
);

CREATE TABLE water_lab_analysis (
                                    id                 UUID PRIMARY KEY,
                                    farm_id            UUID        NOT NULL,
                                    pond_id            UUID        NOT NULL,
                                    sampled_at         TIMESTAMPTZ NOT NULL,
                                    lab_name           VARCHAR(200),
                                    file_url           VARCHAR(500),
                                    notes              VARCHAR(1000),
                                    created_by_user_id UUID,
                                    created_at         TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
                                    CONSTRAINT fk_water_lab_farm FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                                    CONSTRAINT fk_water_lab_pond FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE
);

-- Equipment
CREATE TABLE pond_equipment (
                                id                  UUID PRIMARY KEY,
                                farm_id             UUID         NOT NULL,
                                pond_id             UUID,
                                name                VARCHAR(120) NOT NULL,
                                equipment_type      VARCHAR(40)  NOT NULL,
                                power_kw            NUMERIC(10,4),
                                purchase_cost       NUMERIC(19,4),
                                purchase_currency   VARCHAR(3),
                                purchase_date       DATE,
                                depreciation_months INT,
                                next_service_on     DATE,
                                status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                                voided_at           TIMESTAMPTZ,
                                created_by_user_id  UUID,
                                created_at          TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE equipment_run (
                               id                 UUID PRIMARY KEY,
                               farm_id            UUID        NOT NULL,
                               equipment_id       UUID        NOT NULL,
                               started_at         TIMESTAMPTZ NOT NULL,
                               ended_at           TIMESTAMPTZ,
                               hours              NUMERIC(10,4),
                               notes              VARCHAR(500),
                               created_by_user_id UUID,
                               created_at         TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);