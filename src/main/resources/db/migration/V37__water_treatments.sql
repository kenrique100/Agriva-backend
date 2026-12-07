CREATE TABLE water_treatment (
                                 id UUID PRIMARY KEY,
                                 farm_id UUID NOT NULL,
                                 pond_id UUID NOT NULL,
                                 treatment_type VARCHAR(40) NOT NULL,
                                 product_name VARCHAR(120),
                                 dose NUMERIC(10,4),
                                 dose_unit VARCHAR(20),
                                 purpose VARCHAR(200),
                                 applied_at TIMESTAMPTZ NOT NULL,
                                 withdrawal_days INT,
                                 cost_amount NUMERIC(19,4),
                                 cost_currency VARCHAR(3),
                                 cost_booking_status VARCHAR(20),
                                 voided_at TIMESTAMPTZ,
                                 void_reason VARCHAR(500),
                                 applied_by_user_id UUID,
                                 created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_water_treatment_pond ON water_treatment(pond_id, applied_at DESC);