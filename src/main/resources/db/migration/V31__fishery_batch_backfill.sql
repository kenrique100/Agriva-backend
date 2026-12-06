INSERT INTO fishery_batch (
    id, farm_id, pond_id, species, initial_head_count, current_head_count,
    start_date, status, created_at
)
SELECT
    gen_random_uuid(),
    p.farm_id,
    s.pond_id,
    s.species,
    s.quantity,
    s.quantity,
    COALESCE(s.stocked_at, CURRENT_DATE),
    'ACTIVE',
    NOW()
FROM pond_stock s
         JOIN ponds p ON p.id = s.pond_id
WHERE s.quantity > 0
  AND NOT EXISTS (
    SELECT 1
    FROM fishery_batch fb
    WHERE fb.pond_id = s.pond_id
      AND LOWER(fb.species) = LOWER(s.species)
      AND fb.status = 'ACTIVE'
);