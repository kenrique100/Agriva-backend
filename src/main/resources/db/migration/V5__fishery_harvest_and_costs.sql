-- V5  Fishery harvest, harvest payments, cost booking (depend on finance)

CREATE TABLE harvest (
                         id                    UUID PRIMARY KEY,
                         farm_id               UUID        NOT NULL,
                         pond_id               UUID        NOT NULL,
                         batch_id              UUID,
                         species               VARCHAR(50) NOT NULL,
                         quantity              BIGINT      NOT NULL,
                         total_weight_kg       NUMERIC(14,3),
                         avg_weight_g          NUMERIC(14,3),
                         harvested_at          DATE        NOT NULL,
                         buyer                 VARCHAR(100),
                         notes                 VARCHAR(500),
                         customer_name         VARCHAR(120),
                         unit_price            NUMERIC(19,4),
                         sale_currency         VARCHAR(3),
                         sale_total            NUMERIC(19,4),
                         amount_received       NUMERIC(19,4) DEFAULT 0,
                         income_booking_status VARCHAR(40),
                         income_booking_error  VARCHAR(255),
                         linked_income_id      UUID,
                         override_withdrawal   BOOLEAN NOT NULL DEFAULT FALSE,
                         override_reason       VARCHAR(500),
                         voided_at             TIMESTAMPTZ,
                         void_reason           VARCHAR(500),
                         voided_by_user_id     UUID,
                         created_by_user_id    UUID,
                         created_at            TIMESTAMP NOT NULL DEFAULT NOW(),
                         CONSTRAINT fk_harvest_farm    FOREIGN KEY (farm_id) REFERENCES farms (id) ON DELETE CASCADE,
                         CONSTRAINT fk_harvest_pond    FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE CASCADE,
                         CONSTRAINT fk_harvest_income  FOREIGN KEY (linked_income_id) REFERENCES income (id) ON DELETE SET NULL,
                         CONSTRAINT fk_harvest_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
                         CONSTRAINT chk_harvest_quantity_positive CHECK (quantity > 0),
                         CONSTRAINT chk_harvest_weight_positive   CHECK (total_weight_kg IS NULL OR total_weight_kg > 0)
);
CREATE INDEX idx_harvest_farm_date ON harvest (farm_id, harvested_at DESC);
CREATE INDEX idx_harvest_pond_date ON harvest (pond_id, harvested_at DESC);
CREATE INDEX idx_harvest_income    ON harvest (linked_income_id) WHERE linked_income_id IS NOT NULL;

CREATE TABLE harvest_payment (
                                 id                 UUID PRIMARY KEY,
                                 farm_id            UUID          NOT NULL,
                                 harvest_id         UUID          NOT NULL,
                                 amount             NUMERIC(19,4) NOT NULL,
                                 currency           VARCHAR(3)    NOT NULL,
                                 received_on        DATE          NOT NULL,
                                 notes              VARCHAR(255),
                                 created_by_user_id UUID,
                                 created_at         TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
                                 CONSTRAINT fk_harvest_payment_harvest FOREIGN KEY (harvest_id) REFERENCES harvest (id)
);

CREATE TABLE cost_booking (
                              id                UUID PRIMARY KEY,
                              farm_id           UUID          NOT NULL,
                              pond_id           UUID,
                              source_type       VARCHAR(40)   NOT NULL,
                              source_id         UUID          NOT NULL,
                              amount            NUMERIC(19,4) NOT NULL,
                              currency          VARCHAR(3)    NOT NULL,
                              status            VARCHAR(20)   NOT NULL DEFAULT 'UNBOOKED',
                              error_message     VARCHAR(255),
                              linked_expense_id UUID,
                              retry_count       INT NOT NULL DEFAULT 0,
                              next_retry_at     TIMESTAMPTZ,
                              created_at        TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
                              updated_at        TIMESTAMPTZ,
                              CONSTRAINT uq_cost_booking_source UNIQUE (farm_id, source_type, source_id)
);
CREATE INDEX idx_cost_booking_status ON cost_booking (farm_id, status);
CREATE INDEX idx_cost_booking_retry  ON cost_booking (status, next_retry_at) WHERE status = 'FAILED';