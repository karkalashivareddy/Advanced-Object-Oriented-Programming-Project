ALTER TABLE outbox_events ADD COLUMN lease_until TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_outbox_processing_lease ON outbox_events(status, lease_until);
