CREATE TABLE feed_formulation_forecast (
                                           id                    UUID PRIMARY KEY,
                                           farm_id               UUID NOT NULL,
                                           consumer_type         VARCHAR(20) NOT NULL,
                                           cohort_id             UUID,
                                           species               VARCHAR(50) NOT NULL,
                                           production_type       VARCHAR(30),
                                           growth_stage          VARCHAR(30),
                                           target_quantity_kg    NUMERIC(19,4) NOT NULL,
                                           provider              VARCHAR(40) NOT NULL,
                                           model                 VARCHAR(60) NOT NULL,
                                           prompt_version        VARCHAR(20) NOT NULL,
                                           status                VARCHAR(20) NOT NULL,
                                           request_snapshot      TEXT,
                                           response_snapshot     TEXT,
                                           validation_result     TEXT,
                                           error_details         TEXT,
                                           created_by_user_id    UUID,
                                           generated_at          TIMESTAMP,
                                           approved_by_user_id   UUID,
                                           approved_at           TIMESTAMP,
                                           deleted_at            TIMESTAMPTZ,
                                           created_by            VARCHAR(50),
                                           updated_by            VARCHAR(50),
                                           created_at            TIMESTAMP NOT NULL DEFAULT NOW(),
                                           updated_at            TIMESTAMP NOT NULL DEFAULT NOW(),
                                           version               BIGINT NOT NULL DEFAULT 0,
                                           CONSTRAINT fk_fff_farm    FOREIGN KEY (farm_id)             REFERENCES farms (id) ON DELETE CASCADE,
                                           CONSTRAINT fk_fff_creator FOREIGN KEY (created_by_user_id)  REFERENCES users (id) ON DELETE SET NULL,
                                           CONSTRAINT fk_fff_approver FOREIGN KEY (approved_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                                           CONSTRAINT chk_fff_consumer_type
                                               CHECK (consumer_type IN ('FISHERY','POULTRY','LIVESTOCK','OTHER')),
                                           CONSTRAINT chk_fff_status
                                               CHECK (status IN ('PENDING','PROCESSING','GENERATED','VALIDATED',
                                                                 'APPROVED','REJECTED','FAILED','PRODUCED')),
                                           CONSTRAINT chk_fff_target_positive CHECK (target_quantity_kg > 0)
);

CREATE INDEX idx_fff_farm ON feed_formulation_forecast (farm_id);
CREATE INDEX idx_fff_farm_status ON feed_formulation_forecast (farm_id, status)
    WHERE deleted_at IS NULL;
CREATE INDEX idx_fff_farm_created ON feed_formulation_forecast (farm_id, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE feed_formulation_forecast_line (
                                                id                      UUID PRIMARY KEY,
                                                forecast_id             UUID NOT NULL,
                                                ingredient_id           UUID NOT NULL,
                                                inclusion_percent       NUMERIC(7,4) NOT NULL,
                                                calculated_quantity_kg  NUMERIC(19,4),
                                                ai_explanation          TEXT,
                                                CONSTRAINT fk_fffl_forecast FOREIGN KEY (forecast_id) REFERENCES feed_formulation_forecast (id) ON DELETE CASCADE,
                                                CONSTRAINT fk_fffl_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id) ON DELETE CASCADE,
                                                CONSTRAINT chk_fffl_percent CHECK (inclusion_percent > 0 AND inclusion_percent <= 100)
);

CREATE INDEX idx_fffl_forecast ON feed_formulation_forecast_line (forecast_id);
CREATE INDEX idx_fffl_ingredient ON feed_formulation_forecast_line (ingredient_id);