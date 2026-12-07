UPDATE feeding_event fe
SET fishery_batch_id = NULL
WHERE fishery_batch_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM fishery_batch fb WHERE fb.id = fe.fishery_batch_id);

UPDATE demand_forecast df
SET fishery_batch_id = NULL
WHERE fishery_batch_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM fishery_batch fb WHERE fb.id = df.fishery_batch_id);

-- Add foreign key constraints
ALTER TABLE feeding_event
    ADD CONSTRAINT fk_feeding_event_fishery_batch
        FOREIGN KEY (fishery_batch_id) REFERENCES fishery_batch(id) ON DELETE SET NULL;

ALTER TABLE demand_forecast
    ADD CONSTRAINT fk_demand_forecast_fishery_batch
        FOREIGN KEY (fishery_batch_id) REFERENCES fishery_batch(id) ON DELETE SET NULL;