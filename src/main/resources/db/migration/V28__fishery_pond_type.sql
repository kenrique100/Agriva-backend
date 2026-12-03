ALTER TABLE ponds ADD COLUMN pond_type VARCHAR(30);

CREATE INDEX idx_ponds_farm_type
    ON ponds (farm_id, pond_type)
    WHERE deleted_at IS NULL;