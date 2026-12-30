-- Existing PostgreSQL, after admin-1.1-postgresql.sql. No inferred attendance or consent.
BEGIN;
ALTER TABLE users ADD COLUMN IF NOT EXISTS birthday varchar(5),
    ADD COLUMN IF NOT EXISTS crm_consent boolean,
    ADD COLUMN IF NOT EXISTS crm_version bigint,
    ADD COLUMN IF NOT EXISTS consent_at timestamp(6) with time zone;
ALTER TABLE salon_settings ADD COLUMN IF NOT EXISTS earn_percent integer,
    ADD COLUMN IF NOT EXISTS spend_percent integer,
    ADD COLUMN IF NOT EXISTS return_days integer,
    ADD COLUMN IF NOT EXISTS inactive_days integer,
    ADD COLUMN IF NOT EXISTS birthday_enabled boolean,
    ADD COLUMN IF NOT EXISTS review_enabled boolean,
    ADD COLUMN IF NOT EXISTS return_enabled boolean;
ALTER TABLE booking_requests ADD COLUMN IF NOT EXISTS attended boolean,
    ADD COLUMN IF NOT EXISTS reward_rate integer,
    ADD COLUMN IF NOT EXISTS redeemed integer,
    ADD COLUMN IF NOT EXISTS rating integer,
    ADD COLUMN IF NOT EXISTS feedback varchar(800);
CREATE TABLE IF NOT EXISTS crm_delivery (
    event_key varchar(100) PRIMARY KEY, client_id bigint NOT NULL REFERENCES users(id),
    kind varchar(24) NOT NULL, visit_id bigint, attempts integer NOT NULL,
    sent_at timestamp(6) with time zone, retry_at timestamp(6) with time zone
);
CREATE INDEX IF NOT EXISTS crm_delivery_client ON crm_delivery(client_id);
COMMIT;
