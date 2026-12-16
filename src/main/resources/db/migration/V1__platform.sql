-- V1  Platform: shared infrastructure and partition utilities
-- Spring Modulith event publication registry
CREATE TABLE event_publication (
                                   id               UUID        NOT NULL PRIMARY KEY,
                                   listener_id      TEXT        NOT NULL,
                                   event_type       TEXT        NOT NULL,
                                   serialized_event TEXT        NOT NULL,
                                   publication_date TIMESTAMPTZ NOT NULL,
                                   completion_date  TIMESTAMPTZ
);
CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_completion_date_idx ON event_publication (completion_date);

-- Kafka consumer idempotency
CREATE TABLE consumer_processed_events (
                                           event_id       UUID         NOT NULL,
                                           consumer_group VARCHAR(100) NOT NULL,
                                           processed_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
                                           PRIMARY KEY (event_id, consumer_group)
);
CREATE INDEX idx_consumer_processed_at ON consumer_processed_events (processed_at);

-- Authentication audit
CREATE TABLE auth_events (
                             id         UUID PRIMARY KEY,
                             user_id    UUID,
                             event_type VARCHAR(50) NOT NULL,
                             ip_address VARCHAR(45),
                             user_agent VARCHAR(500),
                             metadata   JSONB,
                             created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_auth_events_user    ON auth_events (user_id, created_at DESC);
CREATE INDEX idx_auth_events_created ON auth_events (created_at DESC);

-- Monthly range-partition helpers
-- Both are called by RetentionCleanupScheduler.
CREATE OR REPLACE FUNCTION ensure_partitions(
    parent_table TEXT,
    months_ahead INTEGER DEFAULT 3,
    months_back  INTEGER DEFAULT 0
) RETURNS void AS $$
DECLARE
m            INTEGER;
    start_date   DATE;
    end_date     DATE;
    partition_nm TEXT;
    v_relkind    "char";
BEGIN
SELECT c.relkind
INTO v_relkind
FROM pg_class c
         JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE c.relname = parent_table
  AND n.nspname = current_schema();

IF v_relkind IS NULL THEN
        RAISE EXCEPTION 'Table % does not exist in schema %', parent_table, current_schema();
END IF;

    IF v_relkind <> 'p' THEN
        RAISE NOTICE 'Skipping ensure_partitions for %: not a partitioned table (relkind=%)',
            parent_table, v_relkind;
        RETURN;
END IF;

FOR m IN (-months_back)..months_ahead LOOP
        start_date   := DATE_TRUNC('month', CURRENT_DATE + (m || ' months')::INTERVAL)::DATE;
        end_date     := (start_date + INTERVAL '1 month')::DATE;
        partition_nm := parent_table || '_' || TO_CHAR(start_date, 'YYYY_MM');

EXECUTE format(
        'CREATE TABLE IF NOT EXISTS %I PARTITION OF %I FOR VALUES FROM (%L) TO (%L)',
        partition_nm, parent_table, start_date, end_date);
END LOOP;
END;
$$ LANGUAGE plpgsql;

-- A partition is dropped only when its WHOLE month is older than the cutoff.
CREATE OR REPLACE FUNCTION drop_partitions_older_than(
    parent_table TEXT,
    keep_days    INTEGER
) RETURNS INTEGER AS $$
DECLARE
partition_rec RECORD;
    cutoff        DATE;
    dropped       INTEGER := 0;
    p_date        DATE;
    suffix        TEXT;
BEGIN
    cutoff := CURRENT_DATE - keep_days;

FOR partition_rec IN
SELECT inhrelid::regclass::text AS name
FROM pg_inherits
WHERE inhparent = parent_table::regclass
    LOOP
        suffix := substring(partition_rec.name FROM '(\d{4}_\d{2})$');
CONTINUE WHEN suffix IS NULL;

BEGIN
            p_date := TO_DATE(suffix, 'YYYY_MM');
EXCEPTION WHEN OTHERS THEN
            CONTINUE;
END;

        IF (p_date + INTERVAL '1 month')::DATE <= cutoff THEN
            EXECUTE format('DROP TABLE IF EXISTS %s', partition_rec.name);
            dropped := dropped + 1;
END IF;
END LOOP;

RETURN dropped;
END;
$$ LANGUAGE plpgsql;