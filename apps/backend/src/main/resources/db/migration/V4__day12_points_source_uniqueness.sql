-- Day 12 follow-up: enforce one ledger entry per durable source event.

ALTER TABLE points_ledger
ADD CONSTRAINT uq_points_ledger_source UNIQUE (source_type, source_id);
