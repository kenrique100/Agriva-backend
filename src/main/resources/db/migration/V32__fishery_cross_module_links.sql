
ALTER TABLE farms
    ADD COLUMN timezone VARCHAR(50) NOT NULL DEFAULT 'Africa/Douala';

CREATE INDEX idx_farms_timezone ON farms (timezone);

ALTER TABLE income ADD COLUMN pond_id UUID;

ALTER TABLE income
    ADD CONSTRAINT fk_income_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE SET NULL;

CREATE INDEX idx_income_pond_id ON income (pond_id) WHERE pond_id IS NOT NULL;
CREATE INDEX idx_income_farm_pond_date
    ON income (farm_id, pond_id, income_date)
    WHERE deleted_at IS NULL AND pond_id IS NOT NULL;

ALTER TABLE expense ADD COLUMN pond_id UUID;

ALTER TABLE expense
    ADD CONSTRAINT fk_expense_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE SET NULL;

CREATE INDEX idx_expense_pond_id ON expense (pond_id) WHERE pond_id IS NOT NULL;
CREATE INDEX idx_expense_farm_pond_date
    ON expense (farm_id, pond_id, expense_date)
    WHERE deleted_at IS NULL AND pond_id IS NOT NULL;

ALTER TABLE tasks ADD COLUMN pond_id UUID;

ALTER TABLE tasks
    ADD CONSTRAINT fk_tasks_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE SET NULL;

CREATE INDEX idx_tasks_pond_id ON tasks (pond_id) WHERE pond_id IS NOT NULL;

ALTER TABLE demand_forecast ADD COLUMN pond_id UUID;

ALTER TABLE demand_forecast
    ADD CONSTRAINT fk_forecast_pond
        FOREIGN KEY (pond_id) REFERENCES ponds (id) ON DELETE SET NULL;

CREATE INDEX idx_forecast_pond_id
    ON demand_forecast (pond_id)
    WHERE pond_id IS NOT NULL AND deleted_at IS NULL;