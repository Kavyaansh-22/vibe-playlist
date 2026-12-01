-- Flyway runs files in this folder once each, in version order (V1, V2, ...),
-- and records them in the flyway_schema_history table.
-- Never edit a migration after it has run; add a new V<n>__*.sql instead.
--
-- Phase 1 only proves the pipeline works. Real tables arrive in Phase 2.
CREATE EXTENSION IF NOT EXISTS pgcrypto; -- gen_random_uuid() for primary keys later
