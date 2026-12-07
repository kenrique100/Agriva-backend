CREATE TABLE water_monitoring_plan (
                                       id UUID PRIMARY KEY, farm_id UUID NOT NULL, pond_id UUID NOT NULL,
                                       session VARCHAR(20) NOT NULL, frequency_per_day INT NOT NULL DEFAULT 2,
                                       parameters_csv VARCHAR(500), active BOOLEAN DEFAULT TRUE,
                                       created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE water_lab_analysis (
                                    id UUID PRIMARY KEY, farm_id UUID NOT NULL, pond_id UUID NOT NULL,
                                    sampled_at TIMESTAMPTZ NOT NULL, lab_name VARCHAR(200),
                                    file_url VARCHAR(500), notes VARCHAR(1000),
                                    created_by_user_id UUID, created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);