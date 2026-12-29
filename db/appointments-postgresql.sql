-- Run once against a copy of the schema from commit 1e2bf0e before enabling DB_DDL_AUTO=validate.
-- No historical user data is backfilled or removed.
BEGIN;

ALTER TABLE booking_drafts
    ADD COLUMN IF NOT EXISTS specialist varchar(255),
    ADD COLUMN IF NOT EXISTS calendar_start date,
    ADD COLUMN IF NOT EXISTS original_id bigint;

ALTER TABLE booking_requests
    ADD COLUMN IF NOT EXISTS specialist varchar(255),
    ADD COLUMN IF NOT EXISTS duration_minutes integer,
    ADD COLUMN IF NOT EXISTS original_id bigint,
    ADD COLUMN IF NOT EXISTS replaced_by bigint,
    ADD COLUMN IF NOT EXISTS withdrawn boolean,
    ADD COLUMN IF NOT EXISTS remind_at timestamp(6) with time zone;

CREATE TABLE IF NOT EXISTS salon_specialists (name varchar(255) PRIMARY KEY);
INSERT INTO salon_specialists (name) VALUES ('Анна'), ('Мария'), ('Екатерина')
    ON CONFLICT (name) DO NOTHING;

CREATE INDEX IF NOT EXISTS appointments_by_date ON booking_requests (desired_date, status);
CREATE INDEX IF NOT EXISTS appointments_by_original ON booking_requests (original_id);
CREATE INDEX IF NOT EXISTS appointments_due_reminder ON booking_requests (remind_at);

COMMIT;
