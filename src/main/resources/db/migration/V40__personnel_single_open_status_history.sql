DO $$
DECLARE
v RECORD;
BEGIN
FOR v IN
SELECT personnel_id, COUNT(*) AS c
FROM personnel_status_history
WHERE end_timestamp IS NULL
GROUP BY personnel_id
HAVING COUNT(*) > 1
    LOOP
        RAISE EXCEPTION
            'V40: personnel % has % open status-history rows. '
            'Close duplicates before running this migration.',
            v.personnel_id, v.c;
END LOOP;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_personnel_one_open_status_history
    ON personnel_status_history (personnel_id)
    WHERE end_timestamp IS NULL;