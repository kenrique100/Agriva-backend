CREATE TABLE exchange_rates (
                                id              UUID PRIMARY KEY,
                                base_currency   VARCHAR(8)   NOT NULL,
                                target_currency VARCHAR(8)   NOT NULL,
                                exchange_rate   NUMERIC(24, 10) NOT NULL,
                                provider        VARCHAR(64)  NOT NULL,
                                effective_at    DATE         NOT NULL,
                                created_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
                                CONSTRAINT chk_exchange_rate_positive CHECK (exchange_rate > 0),
                                CONSTRAINT chk_exchange_rate_currencies CHECK (base_currency <> target_currency)
);

CREATE INDEX idx_exchange_rates_lookup
    ON exchange_rates (base_currency, target_currency, effective_at DESC);

CREATE UNIQUE INDEX ux_exchange_rates_unique
    ON exchange_rates (base_currency, target_currency, effective_at, provider);

-- Salary payments had no currency column. Add it with XAF default so
-- historical records are treated as XAF (matches the requirement example).
ALTER TABLE salary_payments
    ADD COLUMN currency VARCHAR(8) NOT NULL DEFAULT 'XAF';