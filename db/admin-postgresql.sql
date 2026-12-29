-- Apply to the calendar schema (e3267be) before starting the new application with DB_DDL_AUTO=validate.
-- Existing visits have no recorded price. Do not backfill them using the current price list.
BEGIN;

ALTER TABLE booking_requests
    ADD COLUMN IF NOT EXISTS quoted_price integer,
    ADD COLUMN IF NOT EXISTS quoted_starting_at boolean,
    ADD COLUMN IF NOT EXISTS cancelled_by_studio boolean;

ALTER TABLE salon_specialists
    ADD COLUMN IF NOT EXISTS weekly varchar(255),
    ADD COLUMN IF NOT EXISTS enabled boolean;

CREATE TABLE IF NOT EXISTS salon_settings (
    id bigint PRIMARY KEY,
    revision bigint NOT NULL,
    title varchar(255),
    assistant boolean NOT NULL,
    greeting varchar(500),
    tone varchar(255),
    information varchar(2000)
);

CREATE TABLE IF NOT EXISTS salon_offerings (
    id bigint PRIMARY KEY,
    name varchar(255) NOT NULL UNIQUE,
    minutes integer NOT NULL,
    price integer NOT NULL,
    starting_at boolean NOT NULL,
    active boolean NOT NULL,
    assigned varchar(4096)
);

-- StudioCatalog initialises settings and the original service list transactionally on first startup.
COMMIT;
