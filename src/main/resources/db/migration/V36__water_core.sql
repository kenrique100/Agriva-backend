CREATE TABLE water_threshold (
                                 id UUID PRIMARY KEY,
                                 farm_id UUID,
                                 species VARCHAR(50) NOT NULL DEFAULT 'TILAPIA',
                                 stage VARCHAR(30) NOT NULL DEFAULT 'ALL',
                                 parameter VARCHAR(40) NOT NULL,
                                 optimal_min NUMERIC(10,4),
                                 optimal_max NUMERIC(10,4),
                                 warning_min NUMERIC(10,4),
                                 warning_max NUMERIC(10,4),
                                 critical_min NUMERIC(10,4),
                                 critical_max NUMERIC(10,4),
                                 unit VARCHAR(20),
                                 needs_review BOOLEAN NOT NULL DEFAULT FALSE,
                                 created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_water_threshold_lookup ON water_threshold(species, stage, parameter);

CREATE TABLE water_reading (
                               id UUID PRIMARY KEY,
                               farm_id UUID NOT NULL,
                               pond_id UUID NOT NULL,
                               measured_at TIMESTAMPTZ NOT NULL,
                               session VARCHAR(20) NOT NULL DEFAULT 'MORNING',
                               source VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
                               temperature_c NUMERIC(10,4),
                               dissolved_oxygen_mg_l NUMERIC(10,4),
                               ph NUMERIC(10,4),
                               ammonia_mg_l NUMERIC(10,4),
                               nitrite_mg_l NUMERIC(10,4),
                               nitrate_mg_l NUMERIC(10,4),
                               alkalinity_mg_l NUMERIC(10,4),
                               hardness_mg_l NUMERIC(10,4),
                               salinity_ppt NUMERIC(10,4),
                               turbidity_ntu NUMERIC(10,4),
                               status VARCHAR(20),
                               notes VARCHAR(500),
                               voided_at TIMESTAMPTZ,
                               void_reason VARCHAR(500),
                               created_by_user_id UUID,
                               created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_water_reading_pond_time ON water_reading(pond_id, measured_at DESC);

-- Seed default tilapia thresholds (advisory, needs_review flags set)
INSERT INTO water_threshold (id, species, stage, parameter, optimal_min, optimal_max, warning_min, warning_max, critical_min, critical_max, unit, needs_review) VALUES
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'TEMPERATURE',    26, 30, 22, 33, 18, 36, 'C',         FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'DISSOLVED_OXYGEN',  5, 8,  3,  12, 2,  20, 'mg/L',   FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'PH',              6.5, 8.5, 6.0, 9.0, 5.0, 10.0, 'pH',   FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'AMMONIA',          0, 0.05, 0.05, 0.3, 0.3, 1.0, 'mg/L', FALSE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'NITRITE',          0, 0.1, 0.1, 0.5, 0.5, 2.0,  'mg/L', TRUE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'NITRATE',          0, 50,  50, 100, 100, 300,   'mg/L', TRUE),
                                                                                                                                                                    (gen_random_uuid(), 'TILAPIA', 'ALL', 'ALKALINITY',      80, 200, 50, 300, 30, 500,   'mg/L', TRUE);