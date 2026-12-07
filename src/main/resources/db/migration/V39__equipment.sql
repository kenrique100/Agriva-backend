CREATE TABLE pond_equipment (
                                id UUID PRIMARY KEY, farm_id UUID NOT NULL, pond_id UUID,
                                name VARCHAR(120) NOT NULL, equipment_type VARCHAR(40) NOT NULL,
                                power_kw NUMERIC(10,4), purchase_cost NUMERIC(19,4),
                                purchase_currency VARCHAR(3), purchase_date DATE,
                                depreciation_months INT, next_service_on DATE,
                                status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                                voided_at TIMESTAMPTZ, created_by_user_id UUID,
                                created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE equipment_run (
                               id UUID PRIMARY KEY, farm_id UUID NOT NULL, equipment_id UUID NOT NULL,
                               started_at TIMESTAMPTZ NOT NULL, ended_at TIMESTAMPTZ,
                               hours NUMERIC(10,4), notes VARCHAR(500),
                               created_by_user_id UUID, created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);