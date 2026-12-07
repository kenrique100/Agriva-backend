-- 1. Extend harvest table
ALTER TABLE harvest
    ADD COLUMN customer_name VARCHAR(120),
    ADD COLUMN unit_price NUMERIC(19,4),
    ADD COLUMN sale_currency VARCHAR(3),
    ADD COLUMN sale_total NUMERIC(19,4),
    ADD COLUMN amount_received NUMERIC(19,4) DEFAULT 0,
    ADD COLUMN income_booking_status VARCHAR(40),
    ADD COLUMN income_booking_error VARCHAR(255),
    ADD COLUMN avg_weight_g NUMERIC(14,3),
    ADD COLUMN batch_id UUID,
    ADD COLUMN voided_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN void_reason VARCHAR(500),
    ADD COLUMN voided_by_user_id UUID;

-- 2. Create harvest_payment table
CREATE TABLE harvest_payment (
                                 id UUID PRIMARY KEY,
                                 farm_id UUID NOT NULL,
                                 harvest_id UUID NOT NULL,
                                 amount NUMERIC(19,4) NOT NULL,
                                 currency VARCHAR(3) NOT NULL,
                                 received_on DATE NOT NULL,
                                 notes VARCHAR(255),
                                 created_by_user_id UUID,
                                 created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
                                 CONSTRAINT fk_harvest_payment_harvest FOREIGN KEY (harvest_id) REFERENCES harvest(id)
);

-- 3. Create cost_booking table
CREATE TABLE cost_booking (
                              id UUID PRIMARY KEY,
                              farm_id UUID NOT NULL,
                              pond_id UUID,
                              source_type VARCHAR(40) NOT NULL,
                              source_id UUID NOT NULL,
                              amount NUMERIC(19,4) NOT NULL,
                              currency VARCHAR(3) NOT NULL,
                              status VARCHAR(20) NOT NULL DEFAULT 'UNBOOKED',
                              error_message VARCHAR(255),
                              linked_expense_id UUID,
                              created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
                              updated_at TIMESTAMP WITH TIME ZONE,
                              CONSTRAINT uq_cost_booking_source UNIQUE (farm_id, source_type, source_id)
);

CREATE INDEX idx_cost_booking_status ON cost_booking(farm_id, status);